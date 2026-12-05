/*
 * Decodes one JPEG 2000 picture held in memory into 8-bit samples, for the decoder adocent runs as
 * WebAssembly inside the Java process. build.sh compiles this file together with OpenJPEG.
 *
 * jpeg2000_decode reads a JP2 file or a raw J2K codestream and answers a block allocated with malloc,
 * which the caller frees with free. The block opens with four 32-bit integers: the status, the width,
 * the height and the number of channels. On status 0 the samples follow, row after row, the channels of
 * each pixel side by side, each sample scaled to 8 bits. Any other status means nothing was decoded:
 * 1 for input too short to be a picture, 2 for a picture OpenJPEG could not decode, and 3 for one that
 * would not fit in memory.
 *
 * The channels are gray, gray and alpha, red, green and blue, or red, green, blue and alpha, whatever
 * the picture stores. Colour stored as YCbCr or CMYK is converted to RGB, a component stored at a
 * lower resolution than the picture is enlarged to it, and a sample of more than 8 bits keeps its
 * highest 8. That loses what a reader of the page does not see and nothing the page is read for.
 */

#include <openjpeg.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

enum { HEADER = 16, OK = 0, TOO_SHORT = 1, UNDECODABLE = 2, TOO_LARGE = 3 };

/* The most samples an answer may hold: the memory the module may grow to, which build.sh caps. */
static const uint64_t MOST_SAMPLES = ((uint64_t) 1 << 30) - HEADER;

typedef struct {
    const uint8_t *data;
    size_t length;
    size_t position;
} source;

static OPJ_SIZE_T source_read(void *buffer, OPJ_SIZE_T wanted, void *user) {
    source *from = user;
    if (from->position >= from->length) {
        return (OPJ_SIZE_T) -1;
    }
    size_t left = from->length - from->position;
    size_t taken = left < wanted ? left : wanted;
    memcpy(buffer, from->data + from->position, taken);
    from->position += taken;
    return taken;
}

static OPJ_OFF_T source_skip(OPJ_OFF_T wanted, void *user) {
    source *from = user;
    if (wanted < 0) {
        return -1;
    }
    size_t left = from->length - from->position;
    size_t taken = (size_t) wanted < left ? (size_t) wanted : left;
    from->position += taken;
    return (OPJ_OFF_T) taken;
}

static OPJ_BOOL source_seek(OPJ_OFF_T target, void *user) {
    source *from = user;
    if (target < 0 || (size_t) target > from->length) {
        return OPJ_FALSE;
    }
    from->position = (size_t) target;
    return OPJ_TRUE;
}

static void silent(const char *message, void *user) {
    (void) message;
    (void) user;
}

static uint8_t *answered(int32_t status) {
    int32_t *block = calloc(1, HEADER);
    if (block) {
        block[0] = status;
    }
    return (uint8_t *) block;
}

static opj_image_t *decoded(const uint8_t *data, size_t length) {
    int codestream = data[0] == 0xFF && data[1] == 0x4F;
    opj_codec_t *codec = opj_create_decompress(codestream ? OPJ_CODEC_J2K : OPJ_CODEC_JP2);
    if (!codec) {
        return NULL;
    }
    opj_set_info_handler(codec, silent, NULL);
    opj_set_warning_handler(codec, silent, NULL);
    opj_set_error_handler(codec, silent, NULL);
    opj_dparameters_t parameters;
    opj_set_default_decoder_parameters(&parameters);
    source from = {data, length, 0};
    opj_stream_t *stream = opj_stream_create(1 << 16, OPJ_TRUE);
    opj_image_t *image = NULL;
    if (stream && opj_setup_decoder(codec, &parameters)) {
        opj_stream_set_user_data(stream, &from, NULL);
        opj_stream_set_user_data_length(stream, (OPJ_UINT64) length);
        opj_stream_set_read_function(stream, source_read);
        opj_stream_set_skip_function(stream, source_skip);
        opj_stream_set_seek_function(stream, source_seek);
        int whole = opj_read_header(stream, codec, &image) && opj_decode(codec, stream, image)
            && opj_end_decompress(codec, stream);
        if (!whole && image) {
            opj_image_destroy(image);
            image = NULL;
        }
    }
    if (stream) {
        opj_stream_destroy(stream);
    }
    opj_destroy_codec(codec);
    return image;
}

/* The value of one component at one pixel of the picture, unsigned, at the component's own precision. */
static int64_t sample(const opj_image_comp_t *component, uint32_t x, uint32_t y) {
    uint32_t across = component->dx ? x / component->dx : x;
    uint32_t down = component->dy ? y / component->dy : y;
    if (across >= component->w) {
        across = component->w - 1;
    }
    if (down >= component->h) {
        down = component->h - 1;
    }
    int64_t value = component->data[(size_t) down * component->w + across];
    return component->sgnd ? value + ((int64_t) 1 << (component->prec - 1)) : value;
}

static uint8_t eight_bits(int64_t value, uint32_t precision) {
    uint32_t bits = precision < 1 ? 1 : precision > 32 ? 32 : precision;
    int64_t top = ((int64_t) 1 << bits) - 1;
    int64_t bounded = value < 0 ? 0 : value > top ? top : value;
    if (bits > 8) {
        return (uint8_t) (bounded >> (bits - 8));
    }
    return (uint8_t) (bounded * 255 / (top ? top : 1));
}

static uint8_t bounded_byte(double value) {
    return (uint8_t) (value < 0 ? 0 : value > 255 ? 255 : value + 0.5);
}

/* Writes one pixel as RGB, from components that hold RGB, YCbCr or CMYK. */
static void colour(const opj_image_t *image, uint32_t x, uint32_t y, uint8_t *pixel) {
    const opj_image_comp_t *c = image->comps;
    if (image->color_space == OPJ_CLRSPC_CMYK && image->numcomps >= 4) {
        double black = 1.0 - eight_bits(sample(&c[3], x, y), c[3].prec) / 255.0;
        for (int i = 0; i < 3; i++) {
            pixel[i] = bounded_byte(255.0 * (1.0 - eight_bits(sample(&c[i], x, y), c[i].prec) / 255.0) * black);
        }
        return;
    }
    if (image->color_space == OPJ_CLRSPC_SYCC || image->color_space == OPJ_CLRSPC_EYCC) {
        double luma = eight_bits(sample(&c[0], x, y), c[0].prec);
        double blue = eight_bits(sample(&c[1], x, y), c[1].prec) - 128.0;
        double red = eight_bits(sample(&c[2], x, y), c[2].prec) - 128.0;
        pixel[0] = bounded_byte(luma + 1.402 * red);
        pixel[1] = bounded_byte(luma - 0.344136 * blue - 0.714136 * red);
        pixel[2] = bounded_byte(luma + 1.772 * blue);
        return;
    }
    for (int i = 0; i < 3; i++) {
        pixel[i] = eight_bits(sample(&c[i], x, y), c[i].prec);
    }
}

/* The component that carries opacity, or -1 where the picture has none. */
static int opacity(const opj_image_t *image, int colours) {
    for (uint32_t i = 0; i < image->numcomps; i++) {
        if (image->comps[i].alpha) {
            return (int) i;
        }
    }
    int stored = image->color_space == OPJ_CLRSPC_CMYK ? 4 : colours;
    return (int) image->numcomps == stored + 1 ? stored : -1;
}

uint8_t *jpeg2000_decode(const uint8_t *data, int32_t length) {
    if (!data || length < 12) {
        return answered(TOO_SHORT);
    }
    opj_image_t *image = decoded(data, (size_t) length);
    if (!image || image->numcomps < 1 || image->x1 <= image->x0 || image->y1 <= image->y0) {
        if (image) {
            opj_image_destroy(image);
        }
        return answered(UNDECODABLE);
    }
    /* As opj_decompress reads it: three components with subsampled chroma are YCbCr even unlabelled. */
    if (image->numcomps >= 3 && image->color_space != OPJ_CLRSPC_SYCC && image->comps[0].dx == 1
        && image->comps[0].dy == 1 && (image->comps[1].dx != 1 || image->comps[1].dy != 1)) {
        image->color_space = OPJ_CLRSPC_SYCC;
    }
    int colours = image->numcomps >= 3 ? 3 : 1;
    int alpha = opacity(image, colours);
    int channels = colours + (alpha >= 0 ? 1 : 0);
    uint32_t width = image->x1 - image->x0;
    uint32_t height = image->y1 - image->y0;
    /*
     * Counted in 64 bits, where two 32-bit sizes cannot wrap, and the pixels bounded before the channels
     * multiply them, so no picture the format can state wraps the count of a 32-bit module.
     */
    uint64_t pixels = (uint64_t) width * height;
    uint64_t samples = pixels <= MOST_SAMPLES ? pixels * (uint64_t) channels : MOST_SAMPLES + 1;
    uint8_t *block = samples <= MOST_SAMPLES ? malloc(HEADER + (size_t) samples) : NULL;
    if (!block) {
        opj_image_destroy(image);
        return answered(TOO_LARGE);
    }
    int32_t *header = (int32_t *) block;
    header[0] = OK;
    header[1] = (int32_t) width;
    header[2] = (int32_t) height;
    header[3] = channels;
    uint8_t *pixel = block + HEADER;
    for (uint32_t y = 0; y < height; y++) {
        for (uint32_t x = 0; x < width; x++) {
            if (colours == 3) {
                colour(image, x, y, pixel);
            } else {
                pixel[0] = eight_bits(sample(&image->comps[0], x, y), image->comps[0].prec);
            }
            if (alpha >= 0) {
                pixel[colours] = eight_bits(sample(&image->comps[alpha], x, y), image->comps[alpha].prec);
            }
            pixel += channels;
        }
    }
    opj_image_destroy(image);
    return block;
}
