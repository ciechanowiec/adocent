package eu.ciechanowiec.adocent.rule.prose.mechanics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Which commas before a conjunction belong to a series, and which set off an introduction, a clause or
 * an appositive.
 */
class OxfordCommaTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Once the bell has rung, the pupils and the teachers leave the hall.",
            "Once done, commit and push.",
            "Last night, the server and the router failed.",
            "Every Monday, the editor and the author meet.",
            "The next day, the client and the vendor signed.",
            "The lesson finished, the pupils and the teachers leave the hall.",
            "Normally, the server and the router restart.",
            "Finally, commit and push.",
            "First, commit and push.",
            "Next, save and exit.",
            "Working together, the editor and the author finish early.",
            "The test failed, the server and the router crashed.",
            "The plan has two parts, a draft and a review.",
            "There are two roles, an editor and an author.",
            "The server, a small box, starts and stops.",
            "The build done, commit and push.",
            "Last night, after a crash, the server and the router failed.",
            "By May 3, 2026, the roof and the walls collapsed.",
            "Provided the build passes, the tag and the image are published.",
            "Upon arrival, the pilot and the crew fill the form.",
            "During an outage, the queue and the cache fill.",
            "Whenever a node fails, the queue and the cache fill.",
            "Today, the editor and the author agree.",
            "Contact Anna Kowalska, the owner and the maintainer.",
            "Yes, the editor and the author agree.",
            "Each year, the plan and the budget change.",
            "When done, commit and push.",
            "If the build fails, fix and retry.",
            "As soon as the job ends, the log and the report appear.",
            "Although the test passed, the log and the report differ.",
            "This week, the design and the code are frozen.",
            "Two hours later, the pump and the valve stopped.",
            "Sadly, the map and the guide are outdated.",
            "In short, the map and the guide are outdated.",
            "Then, stop and wait.",
            "Having read the terms, the buyer and the seller sign.",
            "Given a valid token, the client and the server connect.",
            "Its owner gone, the shop and the garden decayed.",
            "The key has both halves, a public part and a private part.",
            "The queue, a simple list, grows and shrinks.",
            "He met a couple, a baker and a teacher.",
            "Despite the delay, the design and the code are ready.",
            "Instead, the author and the editor share a draft.",
            "Before 2020, the city and the state paid.",
            "At night, the pump and the valve stay closed.",
            "The deadline passed, the buyer and the seller walked away.",
            "No matter the cause, the buyer and the seller share the loss.",
            "Whether it rains or not, the pump and the valve work.",
            "Most days, the pump and the valve work.",
            "Assuming the key is valid, the client and the server connect.",
            "Otherwise, stop and wait.",
            "Any clerk can, upon finding a mistake, stop the press and mend the plate.",
            "At most two may enter; if one guest comes, the first seat is taken and the second seat stays empty.",
            "The order lists five hundred books, each with a paper cover and a ribbon.",
            "The letter goes to both, the owner and the tenant.",
            "We settle this here, once and for all.",
            "The law binds the buyer, directly or indirectly."
        }
    )
    void leavesASentenceWithoutASeriesAlone(String prose, @TempDir Path root) {
        assertEquals(0, findings(prose, root), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Pack a torch, a blanket and a radio.",
            "A torch, a blanket and a radio are missing.",
            "The editor, the author and the reviewer sign the form.",
            "The pool holds sockets, buffers and timers.",
            "Commit, push and tag.",
            "Stop the job, commit and push.",
            "When done, commit, push and tag.",
            "Once the bell has rung, the pupils, the teachers and the guests leave.",
            "Last night, the server, the router and the switch failed.",
            "Finally, commit, push and tag.",
            "The scripts fetch, build and deploy.",
            "Yesterday we bought a tent, a stove and a map.",
            "The report names the sponsor, the buyer and the seller.",
            "It ships with manuals, a cable and a charger.",
            "Run it quickly, quietly and safely.",
            "The kit holds dry food, clean water, spare batteries and a first aid manual.",
            "We need water, food, rest and sleep.",
            "In the kit we keep a torch, a blanket and a radio.",
            "The flag is red, white and blue.",
            "Send the form by mail, fax, email or in person.",
            "A user, a role or a group is required.",
            "The invoice, the receipt and the contract match.",
            "The pump, the valve and the filter leak.",
            "Buy a pen, a ruler and an eraser.",
            "We sell a map, a compass and a user guide.",
            "She brought bread, a knife and a plate.",
            "The law covers the owner, the tenant or the guest.",
            "Read, write and count.",
            "The tool parses, checks and prints.",
            "The colors are green, yellow and black.",
            "A buyer, a seller or a broker can sign.",
            "The service stores names, addresses and phones.",
            "After the test, clean the bench, the pump and the valve.",
            "Next, open the lid, the valve and the drain.",
            "Every page needs a title, a date and an author.",
            "This week, the design, the code and the tests are frozen.",
            "With this order you get a pump, a valve and a filter.",
            "Each room has a bed, a desk and a lamp.",
            "The two teams share a room, a printer and a phone.",
            "The judge, the clerk and the lawyer left.",
            "Open the file, edit and save.",
            "My brother, his wife and a friend came.",
            "Pack 1,000 pens, a ruler and a map.", "He bought a map, a tent and a stove once.",
            "It is simple, tried and true.",
            "The answer may be positive, negative or zero.",
            "Using various tools, methods and tricks.",
            "The trip is long, so bring a map, a list and a pen.",
            "Often we pick details such as the name, the color, the size and so on."
        }
    )
    void reportsASeriesWithoutItsFinalComma(String prose, @TempDir Path root) {
        assertEquals(1, findings(prose, root), prose);
    }

    @SneakyThrows
    private static int findings(String prose, Path root) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title%n%n%s%n".formatted(prose));
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(file), Language.ENGLISH).parsed();
        return new OxfordComma().findings(document).size();
    }
}
