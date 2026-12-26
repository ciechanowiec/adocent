<?xml version="1.0" encoding="UTF-8"?>
<xsl:stylesheet version="1.0"
                xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
                xmlns:d="http://docbook.org/ns/docbook"
                exclude-result-prefixes="d">
    <xsl:output method="xml" encoding="UTF-8" indent="no" omit-xml-declaration="yes"/>

    <xsl:template match="@*|node()">
        <xsl:copy>
            <xsl:apply-templates select="@*|node()"/>
        </xsl:copy>
    </xsl:template>

    <xsl:template match="d:literal[descendant::d:link or ancestor::d:link][*]">
        <xsl:apply-templates mode="code"/>
    </xsl:template>

    <xsl:template match="*" mode="code">
        <xsl:copy>
            <xsl:copy-of select="@*"/>
            <xsl:apply-templates mode="code"/>
        </xsl:copy>
    </xsl:template>

    <xsl:template match="text()" mode="code">
        <xsl:call-template name="code-text">
            <xsl:with-param name="text" select="."/>
        </xsl:call-template>
    </xsl:template>

    <!-- The DOCX writer trims literal boundaries. Keep separating spaces outside the
         split literals so that preserving a link cannot join adjacent words. -->
    <xsl:template name="code-text">
        <xsl:param name="text"/>
        <xsl:choose>
            <xsl:when test="string-length($text) = 0"/>
            <xsl:when test="starts-with($text, ' ')">
                <xsl:text> </xsl:text>
                <xsl:call-template name="code-text">
                    <xsl:with-param name="text" select="substring($text, 2)"/>
                </xsl:call-template>
            </xsl:when>
            <xsl:when test="substring($text, string-length($text)) = ' '">
                <xsl:call-template name="code-text">
                    <xsl:with-param name="text" select="substring($text, 1, string-length($text) - 1)"/>
                </xsl:call-template>
                <xsl:text> </xsl:text>
            </xsl:when>
            <xsl:otherwise>
                <literal xmlns="http://docbook.org/ns/docbook"><xsl:value-of select="$text"/></literal>
            </xsl:otherwise>
        </xsl:choose>
    </xsl:template>
</xsl:stylesheet>
