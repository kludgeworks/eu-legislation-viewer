<?xml version="1.0" encoding="UTF-8"?>
<!-- SPDX-License-Identifier: MIT -->
<!--
  Formex 4 (any schema version, 05.51 to 06.02.3) → legal-text 1.0.

  Input, one of:
  - a consolidated version: the CONS.ACT file, or CONS.OTH for consolidated documents other than acts;
  - an OJ act, agreement or corrigendum: its package descriptor (DOC, *.doc.xml), which lists the
    main file and the annex files in order; or the ACT, AGR or CORR file alone.
  Other Formex documents (notices, case law, the OJ's tables of contents) are not legal acts: they
  are refused with f:out-of-scope.

  The output validates against legal-text.xsd. An element the converter doesn't know stops the
  transformation (f:unknown), so a new Formex construct shows up as a failing test, not as lost text.

  How to run it, with any XSLT 3 processor (Saxon's command line: -s:<input> -xsl:<this file>):
  - the input document is the initial match selection and the global context item; its system id
    must be set, as the package descriptor's files and the annexes resolve against it;
  - parameter celex: the document's CELEX number, as Cellar has it: required for an OJ act, which
    Formex doesn't carry; for a consolidation, over the one its Formex approximates, which is used
    without it. The document must be the one it names: a consolidation for a consolidation's
    number (sector 0), of the version its date names;
  - parameter converter: the converter's version, stamped on every document (legalText/@converter);
    read from ../version.txt, so the stylesheets and version.txt stay side by side;
  - a refusal is a dynamic error, raised with error(), whose description is the reason and whose
    code is in the namespace https://kludgeworks.groknull.dev/ns/formex-converter: f:out-of-scope
    (not a legal act), f:unknown (Formex the converter doesn't handle yet), f:celex (an OJ act
    without the celex parameter), f:misfiled (a document that isn't the one the celex parameter
    names: Cellar files another document's Formex under it), f:date (a date that isn't one).
  Large documents may need the processor's XML entity limits lifted: Formex has no DTD, but a 104 MB
  annex has over 100,000 entity references (&amp;), above the JDK's default limit.
-->
<xsl:stylesheet version="3.0"
    xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
    xmlns:xs="http://www.w3.org/2001/XMLSchema"
    xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
    xmlns:map="http://www.w3.org/2005/xpath-functions/map"
    xmlns:f="https://kludgeworks.groknull.dev/ns/formex-converter"
    xmlns:lt="https://kludgeworks.groknull.dev/ns/legal-text/1"
    xmlns="https://kludgeworks.groknull.dev/ns/legal-text/1"
    exclude-result-prefixes="#all" expand-text="yes">

  <xsl:include href="tags.xsl"/>
  <xsl:include href="eid.xsl"/>
  <xsl:include href="inline.xsl"/>
  <xsl:include href="occurrences.xsl"/>
  <xsl:include href="articles.xsl"/>
  <xsl:include href="lists.xsl"/>
  <xsl:include href="annexes.xsl"/>
  <xsl:include href="tables.xsl"/>
  <xsl:include href="documents.xsl"/>
  <xsl:include href="math.xsl"/>

  <xsl:output method="xml" encoding="UTF-8" indent="no"/>

  <!-- the input document: what the global variables read (f:documents: the package's files);
       optional, as a test of one template has none -->
  <xsl:global-context-item use="optional" as="document-node()"/>

  <!-- the CELEX number of an OJ act; Formex doesn't carry it (consolidations do) -->
  <xsl:param name="celex" as="xs:string?"/>
  <!-- the converter's version, from ../version.txt -->
  <xsl:param name="converter" as="xs:string" select="normalize-space(unparsed-text('../version.txt', 'UTF-8'))"/>

  <!-- the kinds of division the EU subdivision table names (eid.xsl), as their eIds' codes: part,
       title, chapter, section, subsection; here, where xslt-quality sees every module use it -->
  <xsl:variable name="f:division-codes" as="xs:string+" select="('PRT', 'TIS', 'CPT', 'SCT', 'SBS')"/>

  <xsl:variable name="f:namespace" as="xs:string" select="'https://kludgeworks.groknull.dev/ns/legal-text/1'"/>
  <xsl:variable name="f:schema" as="xs:string" select="'https://kludgeworks.groknull.dev/schema/legal-text/1.0/legal-text.xsd'"/>

  <xsl:mode on-no-match="fail" on-multiple-match="fail" use-accumulators="#all"/>
  <xsl:mode name="document" on-no-match="fail" on-multiple-match="fail"/>
  <xsl:mode name="footnote" on-no-match="fail" on-multiple-match="fail"/>
  <xsl:mode name="recital" on-no-match="fail" on-multiple-match="fail"/>

  <xsl:template match="/">
    <xsl:apply-templates select="*" mode="document"/>
  </xsl:template>

  <!-- the default mode handles the parts of a document (title, preamble, conclusions): anything else fails -->
  <xsl:template match="*" priority="-1">
    <xsl:sequence select="f:unknown(., ())"/>
  </xsl:template>

  <!-- the same, when the root element itself is the input -->
  <xsl:template match="/*">
    <xsl:apply-templates select="." mode="document"/>
  </xsl:template>

  <!-- ============================================================ inputs -->

  <!-- an OJ act's package: the main document, then its annexes in the order the package lists them.
       An annex file can be written as GENERAL (the overview of a third country's law an adequacy
       decision annexes): same shape, TITLE and CONTENTS -->
  <xsl:template match="DOC" mode="document">
    <xsl:variable name="main" as="element()" select="doc(resolve-uri(FMX/DOC.MAIN.PUB/REF.PHYS/@FILE, base-uri(.)))/*"/>
    <xsl:variable name="first-attachment" as="element(DOC.SUB.PUB)?" select="FMX/DOC.SUB.PUB[not(@TYPE = 'ANNEX')][1]"/>
    <xsl:variable name="annexes" as="element()*" select="FMX/DOC.SUB.PUB[@TYPE = 'ANNEX'][empty($first-attachment) or . &lt;&lt; $first-attachment]/REF.PHYS/doc(resolve-uri(@FILE, base-uri(.)))/(ANNEX | GENERAL)"/>
    <!-- a package of something other than a legal act is refused like the document itself -->
    <xsl:if test="not(f:is-act($main))">
      <xsl:apply-templates select="$main" mode="document"/>
    </xsl:if>
    <xsl:sequence select="f:refuse-corrected-notice($main)"/>
    <xsl:call-template name="f:legal-text">
      <xsl:with-param name="act" as="element()" select="$main"/>
      <xsl:with-param name="annexes" as="element()*" select="$annexes"/>
      <xsl:with-param name="package" as="element(DOC)?" select="."/>
      <!-- for an annex file to find what the package files under it -->
      <xsl:with-param name="descriptor" as="element(DOC)" select="." tunnel="yes"/>
    </xsl:call-template>
  </xsl:template>

  <xsl:function name="f:is-act" as="xs:boolean">
    <xsl:param name="e" as="element()"/>
    <xsl:sequence select="exists($e/(self::ACT | self::AGR | self::CORR | self::CONS.ACT | self::CONS.OTH))
        or exists($e/self::GENERAL[CONTENTS/PREAMBLE][CONTENTS/(ARTICLE | DIVISION//ARTICLE)])"/>
  </xsl:function>

  <xsl:template match="ACT | AGR | CORR | CONS.ACT | CONS.OTH | GENERAL[f:is-act(.)]" mode="document">
    <xsl:sequence select="f:refuse-corrected-notice(.)"/>
    <xsl:call-template name="f:legal-text">
      <xsl:with-param name="act" as="element()" select="."/>
    </xsl:call-template>
  </xsl:template>

  <!-- a corrigendum of a notice includes the notice: of the courts (CJT, Case T-499/17) or of a
       competition (COMPETITION, EPSO): not a legal act, refused before anything is written -->
  <xsl:function name="f:refuse-corrected-notice" as="empty-sequence()">
    <xsl:param name="act" as="element()"/>
    <xsl:variable name="notice" as="element()?" select="f:with-included($act)[self::CJT or self::COMPETITION][1]"/>
    <xsl:if test="$notice">
      <xsl:sequence select="error(xs:QName('f:out-of-scope'), 'Not a legal act: corrects a notice (Formex ' || local-name($notice) || ')')"/>
    </xsl:if>
  </xsl:function>

  <!-- notices (GENERAL without an act's preamble and articles), case law, the OJ's tables of contents (PUBLICATION) and the like -->
  <xsl:template match="*" mode="document">
    <xsl:sequence select="error(xs:QName('f:out-of-scope'), 'Not a legal act: Formex ' || local-name() || ' is out of scope')"/>
  </xsl:template>

  <!-- ============================================================ document -->

  <xsl:template name="f:legal-text">
    <xsl:param name="act" as="element()"/>
    <xsl:param name="annexes" as="element()*" select="()"/>
    <xsl:param name="package" as="element(DOC)?" select="()"/>
    <xsl:variable name="consolidated" as="xs:boolean" select="exists($act/(self::CONS.ACT | self::CONS.OTH))"/>
    <!-- where the bibliographic data is, and where the text is -->
    <xsl:variable name="doc" as="element()" select="($act/CONS.DOC, $act/CONS.OTH.DOC, $act)[1]"/>
    <xsl:variable name="info" as="element(INFO.CONSLEG)?" select="$act/INFO.CONSLEG"/>
    <!-- a consolidated treaty (02016E/TXT-20250315) nests its documents, each GENERAL, in one: the
         treaty itself (the one with enacting terms), its protocols, its annexes, the declarations
         and the tables of equivalences. The treaty is the text, the others attached documents.
         If there is no inner document with enacting terms (02016M/TXT, 02005S/TXT), fall back to
         the outer CONS.DOC.GEN -->
    <xsl:variable name="treaty" as="xs:boolean" select="$info/@LEG.VAL = 'TREATY'"/>
    <xsl:variable name="content" as="element()" select="
        (if ($treaty) then $doc/CONS.DOC.GEN/CONS.DOC.GEN[ENACTING.TERMS] else (),
         $doc/CONS.DOC.GEN, $doc)[1]"/>
    <!-- the document's own CELEX number, and the act's: an OJ document's (a corrigendum too: what it
         corrects is Cellar's to say, and may be several documents) is its own -->
    <!-- a consolidation's is Cellar's when given: CONSLEG.REF only approximates it, dropping an
         agreement's suffix (01978A1024(01) as 1978A1024) or folding it into the number
         (02010D0017(01) as 2010D1017). A treaty's CONSLEG.REF is the treaty's, whatever the edition
         (1957E9999): its consolidation is named after the edition, 02016E/TXT-20250315 -->
    <!-- Cellar can hold another document's Formex under a CELEX number: a corrigendum under a
         consolidation's (01997L0024-20131211), or another version of the consolidation
         (02013D0255-20140723 holds the version of 2016-10-01) -->
    <xsl:variable name="document-celex" as="xs:string" select="
        if (not($celex[normalize-space()])) then
          if ($treaty) then '0' || substring(f:celex($doc/FAM.COMP/BIB.DATA/NO.CELEX), 2) || '-' || $info/@START.DATE
          else if ($consolidated) then '0' || $info/@CONSLEG.REF || '-' || $info/@START.DATE
          else error(xs:QName('f:celex'), 'An OJ act needs the $celex parameter')
        else if (starts-with($celex, '0') ne $consolidated) then
          error(xs:QName('f:misfiled'), 'The $celex parameter is ' || (if ($consolidated) then 'an OJ act''s' else 'a consolidation''s')
              || ' (' || $celex || '), but the document is ' || (if ($consolidated) then 'a consolidation' else 'an OJ act')
              || ' (Formex ' || local-name($act) || ')')
        else if ($consolidated and not(ends-with($celex, '-' || $info/@START.DATE))) then
          error(xs:QName('f:misfiled'), 'The $celex parameter is a consolidation''s (' || $celex
              || '), but the document is its version of ' || $info/@START.DATE)
        else $celex"/>
    <!-- a consolidation's act is its base act, whatever its sector (an agreement, 22002A0430(02)):
         CONSLEG.REF only names the consolidation (2002A2430) -->
    <xsl:variable name="act-celex" as="xs:string" select="
        if ($consolidated) then f:celex($doc/FAM.COMP/BIB.DATA/NO.CELEX) else $document-celex"/>
    <!-- a document, so that the deletions pass can use a key -->
    <xsl:variable name="text" as="document-node(element(lt:legalText))">
      <xsl:document>
        <legalText act="{$act-celex}" kind="{if ($consolidated) then 'consolidated' else if ($act/self::CORR) then 'corrigendum' else 'original'}">
          <xsl:attribute name="xsi:schemaLocation" select="$f:namespace || ' ' || $f:schema"/>
          <xsl:if test="$consolidated">
            <xsl:attribute name="version" select="f:date($info/@START.DATE)"/>
          </xsl:if>
          <xsl:attribute name="xml:lang" select="lower-case(($doc/BIB.INSTANCE/LG.DOC, $content/BIB.INSTANCE/LG.DOC)[1])"/>
          <xsl:attribute name="formexVersion" select="f:formex-version($act)"/>
          <xsl:attribute name="converter" select="$converter"/>

          <source celex="{$document-celex}">
            <!-- 06.x: the package descriptor's ELI, as a URI in @ID (the text has an "ELI:" prefix) -->
            <xsl:if test="$package/BIB.DOC/NO.ELI">
              <xsl:attribute name="eli" select="normalize-space($package/BIB.DOC/NO.ELI/@ID)"/>
            </xsl:if>
            <xsl:choose>
              <xsl:when test="$consolidated">
                <xsl:variable name="bib" as="element(BIB.INSTANCE.CONS)?" select="$doc/FAM.COMP/BIB.DATA/BIB.INSTANCE.CONS"/>
                <!-- a treaty's number (2016/C 202/01) is in the title of the CONS.DOC.GEN around its content -->
                <xsl:sequence select="f:publication($bib/DOCUMENT.REF.CONS/COLL, $bib/DOCUMENT.REF.CONS/NO.OJ,
                                                    $bib/DATE/@ISO, $bib/DOCUMENT.REF.CONS/PAGE.FIRST,
                                                    (f:oj-document($bib/DOCUMENT.REF.CONS), ($content, $doc/CONS.DOC.GEN)/TITLE/TI/NO.DOC.C)[1])"/>
              </xsl:when>
              <xsl:when test="$package">
                <xsl:sequence select="f:publication($package/PUBLICATION.REF/COLL, $package/PUBLICATION.REF/NO.OJ,
                                                    $package/PUBLICATION.REF/DATE/@ISO, ($package/FMX/DOC.MAIN.PUB/PAGE.FIRST[. != '0'], $doc/BIB.INSTANCE/PAGE.FIRST)[1],
                                                    (f:oj-document($doc/BIB.INSTANCE/DOCUMENT.REF), $content/TITLE/TI/NO.DOC.C)[1])"/>
              </xsl:when>
              <xsl:otherwise>
                <xsl:variable name="ref" as="element(DOCUMENT.REF)?" select="$doc/BIB.INSTANCE/DOCUMENT.REF"/>
                <xsl:sequence select="f:publication($ref/COLL, $ref/NO.OJ, (), ($doc/BIB.INSTANCE/PAGE.FIRST[. != '0'], $ref/PAGE.FIRST)[1],
                                                    (f:oj-document($ref), $content/TITLE/TI/NO.DOC.C)[1])"/>
              </xsl:otherwise>
            </xsl:choose>
          </source>

          <xsl:if test="$consolidated">
            <lifecycle>
              <!-- the start date is the version's (legalText/@version); an end or production date that is
                   not a date (END.DATE="20062131") is left out -->
              <xsl:if test="$info/@END.DATE != '99999999'">
                <xsl:sequence select="f:date-attribute('end', $info/@END.DATE)"/>
              </xsl:if>
              <!-- INFO.PROD's date: every consolidation has it; INFO.CONSLEG/@CONSLEG.DATE, the same date
                   where both are there, is missing from older ones -->
              <xsl:sequence select="f:date-attribute('produced', $act/INFO.PROD/@PROD.DATE)"/>
              <xsl:if test="$info/@PROD.SEQ">
                <xsl:attribute name="sequence" select="$info/@PROD.SEQ"/>
              </xsl:if>
              <!-- the source's list of the acts the version integrates, as the consolidation's header
                   lists them: each entry in turn, an act that amended an amending act after it (an act
                   is listed as often as the source lists it), by its CELEX number as the source writes
                   it (a malformed one, 1201994N/ACT, too: it is the source's reference, whether or not
                   it can be followed) -->
              <xsl:variable name="amendments" as="element(MOD.ACT)*" select="$doc/FAM.COMP//MOD.ACT[(@TYPE, 'MOD')[1] = 'MOD']"/>
              <xsl:variable name="corrigenda" as="element(CORRIG)*" select="$doc/FAM.COMP//CORRIG"/>
              <xsl:for-each select="$doc/FAM.COMP//(MOD.ACT | CORRIG)[BIB.DATA[normalize-space(NO.CELEX)]]">
                <xsl:variable name="bib" as="element(BIB.DATA)" select="BIB.DATA"/>
                <!-- an amending act's date; a corrigendum has none of its own, so the day it was published -->
                <eventRef type="{if (self::CORRIG) then 'corrigendum' else 'amendment'}" act="{f:celex(normalize-space($bib/NO.CELEX))}">
                  <xsl:sequence select="f:date-attribute('date', (if (self::CORRIG) then ($bib/DATE, $bib/BIB.INSTANCE.CONS/DATE)[1] else $bib/DATE)/@ISO)"/>
                  <!-- the label of the version's tags on what the entry put there (▼M2): an
                       amendment's M and its place among the amendments, a corrigendum's C and its place
                       among the corrigenda; none for an act of another kind (an accession, a repeal) -->
                  <xsl:variable name="amendment" as="xs:integer?" select="(count($amendments[. &lt;&lt; current()]) + 1)[current() intersect $amendments]"/>
                  <xsl:variable name="corrigendum" as="xs:integer?" select="(count($corrigenda[. &lt;&lt; current()]) + 1)[current() intersect $corrigenda]"/>
                  <xsl:if test="exists(($amendment, $corrigendum))">
                    <xsl:attribute name="label" select="$amendment ! ('M' || .), $corrigendum ! ('C' || .)"/>
                  </xsl:if>
                  <xsl:variable name="ref" as="element(DOCUMENT.REF.CONS)?" select="$bib/BIB.INSTANCE.CONS/DOCUMENT.REF.CONS"/>
                  <xsl:sequence select="f:publication($ref/COLL, $ref/NO.OJ, $bib/BIB.INSTANCE.CONS/DATE/@ISO, $ref/PAGE.FIRST, f:oj-document($ref))"/>
                  <xsl:apply-templates select="$bib/TITLE" mode="f:long-title"/>
                </eventRef>
              </xsl:for-each>
            </lifecycle>
          </xsl:if>

          <!-- the title; a second one (a consolidated document can have two) is text of the body -->
          <xsl:apply-templates select="$content/TITLE[1]">
            <xsl:with-param name="outer-title" as="element(TITLE)?" select="$doc/CONS.DOC.GEN/TITLE[$treaty and not($content is $doc/CONS.DOC.GEN)]" tunnel="yes"/>
          </xsl:apply-templates>
          <xsl:variable name="preamble" as="element(PREAMBLE)?" select="($content/PREAMBLE, $content/CONTENTS/PREAMBLE)[1]"/>
          <xsl:apply-templates select="$preamble"/>

          <xsl:variable name="final" as="element(FINAL)?" select="($content/FINAL, $content/CONTENTS/FINAL)[1]"/>

          <body>
            <xsl:call-template name="f:blocks">
              <!-- ACT.GEN: the whole of an act consolidated with a non-regular structure (CONS.DOC.GEN TYPE="OTH.ACT") -->
              <xsl:with-param name="nodes" as="node()*" select="$content/ENACTING.TERMS/node() | $content/CONTENTS/(node() except (CONS.ANNEX, $preamble, $final))
                                                   | $content/CONTENTS.CORR/node() | $content/ACT.GEN | f:document-rest($act, $doc, $content)"/>
              <xsl:with-param name="ctx" as="xs:string*" select="()" tunnel="yes"/>
              <xsl:with-param name="pending" as="processing-instruction()*" select="()" tunnel="yes"/>
              <xsl:with-param name="base" as="xs:string?" select="()" tunnel="yes"/>
            </xsl:call-template>
          </body>

          <xsl:apply-templates select="$final"/>

          <!-- a consolidation's annexes: CONS.ANNEX, or for a non-regular structure CONS.DOC.GEN TYPE="ANNEX" -->
          <xsl:variable name="groups" as="array(element())*" select="f:annex-groups(($content/CONS.ANNEX, $content/CONTENTS/CONS.ANNEX,
                                                              $content/self::CONS.DOC.GEN/CONS.DOC.GEN[@TYPE = 'ANNEX'], $annexes))"/>
          <xsl:variable name="annex-occurrences" as="element()*">
            <xsl:for-each select="$groups">
              <xsl:variable name="fragments" as="element()*" select="?*"/>
              <xsl:apply-templates select="$fragments[1]" mode="annex">
                <xsl:with-param name="fragments" as="element()*" select="$fragments"/>
                <xsl:with-param name="annexCount" as="xs:integer?" select="count($groups)"/>
                <!-- an act whose one unlabelled annex comes beside ANNEX 1, ANNEX 2: that one is anx -->
                <xsl:with-param name="unlabelledCount" as="xs:integer?" select="count($groups[f:annex-label(?1) = ''])"/>
                <xsl:with-param name="annexPosition" as="xs:integer?" select="position()"/>
                <xsl:with-param name="anchor" as="xs:integer?" select="
                    if ($fragments[1][self::ANNEX or self::GENERAL]) then f:node-index($annexes, $fragments[1])
                    else count($fragments[1]/preceding::CONS.ANNEX) + 1"/>
                <xsl:with-param name="ctx" as="xs:string*" select="()" tunnel="yes"/>
                <xsl:with-param name="pending" as="processing-instruction()*" select="()" tunnel="yes"/>
                <xsl:with-param name="base" as="xs:string?" select="()" tunnel="yes"/>
              </xsl:apply-templates>
            </xsl:for-each>
          </xsl:variable>
          <xsl:variable name="letters" as="element()*">
            <xsl:apply-templates select="$content/COLL.LETTERS/LETTER" mode="block">
              <xsl:with-param name="ctx" as="xs:string*" select="()" tunnel="yes"/>
              <xsl:with-param name="pending" as="processing-instruction()*" select="()" tunnel="yes"/>
              <xsl:with-param name="base" as="xs:string?" select="()" tunnel="yes"/>
            </xsl:apply-templates>
          </xsl:variable>
          <!-- attached documents: a consolidation's related documents, a package's entries other than annexes -->
          <xsl:variable name="attachments" as="element()*">
            <xsl:for-each select="(($doc/CONS.DOC.GEN/CONS.DOC.GEN | $content/self::CONS.DOC.GEN/CONS.DOC.GEN) except $content)[not(@TYPE = 'ANNEX')],
                                  $package/FMX/DOC.SUB.PUB[f:is-attachment(.)]">
              <xsl:apply-templates select="." mode="attachment">
                <xsl:with-param name="eid" as="xs:string" select="f:eid((), 'att', string(position()))"/>
              </xsl:apply-templates>
            </xsl:for-each>
          </xsl:variable>
          <!-- the footnotes of the act's file and those it includes, printed after it as each file's are
               (an annex's or an attached document's, in its occurrence): before the annexes if they are
               files of their own, else after them. A consolidated version's table footnotes are its table's -->
          <xsl:variable name="footnotes" as="element()?">
            <xsl:call-template name="f:footnotes">
              <xsl:with-param name="footnotes" as="element(NOTE)*" select="f:with-included($act)//NOTE[not(@NOTE.REF)][not(f:table-footnote(.))]"/>
            </xsl:call-template>
          </xsl:variable>
          <xsl:variable name="files" as="xs:boolean" select="exists($annexes | $package/FMX/DOC.SUB.PUB[f:is-attachment(.)])"/>
          <xsl:sequence select="$footnotes[$files]"/>
          <xsl:if test="$annex-occurrences or $letters or $attachments">
            <annexes>
              <xsl:sequence select="$annex-occurrences, $letters, $attachments"/>
            </annexes>
          </xsl:if>
          <xsl:sequence select="$footnotes[not($files)]"/>
        </legalText>
      </xsl:document>
    </xsl:variable>
    <xsl:variable name="merged" as="document-node()">
      <xsl:document>
        <xsl:apply-templates select="$text/lt:legalText" mode="f:deletions"/>
      </xsl:document>
    </xsl:variable>
    <xsl:variable name="checked" as="document-node()">
      <xsl:document>
        <xsl:apply-templates select="f:levels($merged)/lt:legalText" mode="f:ambiguity"/>
      </xsl:document>
    </xsl:variable>
    <xsl:apply-templates select="$checked/lt:legalText" mode="f:outline"/>
  </xsl:template>

  <!-- the footnotes of one file or table, as a block (none if it has none): a footnote in text an amendment
       deleted is kept, as the text is, inside <deleted>, unless what holds the footnotes is in it already -->
  <xsl:template name="f:footnotes">
    <xsl:param name="footnotes" as="element(NOTE)*"/>
    <xsl:param name="ctx" as="xs:string*" tunnel="yes"/>
    <xsl:if test="$footnotes">
      <footnotes>
        <xsl:for-each-group select="$footnotes" group-adjacent="f:ids(f:deletions(.))[not(. = $ctx)]" composite="yes">
          <xsl:choose>
            <xsl:when test="empty(current-grouping-key())">
              <xsl:apply-templates select="current-group()" mode="footnote"/>
            </xsl:when>
            <xsl:otherwise>
              <xsl:variable name="footnotes" as="element()*">
                <xsl:apply-templates select="current-group()" mode="footnote"/>
              </xsl:variable>
              <xsl:sequence select="f:wrap-deleted(f:deletions(.)[not(f:ids(.) = $ctx)], $footnotes)"/>
            </xsl:otherwise>
          </xsl:choose>
        </xsl:for-each-group>
      </footnotes>
    </xsl:if>
  </xsl:template>

  <!-- ============================================================ levels that share a deleted level's eId -->

  <!-- The first pass makes the eId of a level from its label and its base (annexes.xsl). It does
       that also for a level that an amendment deleted, and that the text keeps in <deleted>. So a
       deleted level and a level at a different place can get one eId. Example: in the annex of
       01971L0250 of 16 February 2005, the deleted point 8 hangs off the annex, the live point 8 is in
       point 12, and the first pass gives the two points anx/pnt_8.
       This pass looks only at the output. Two levels compete only if the first pass gave them one
       eId, they are in one container (the element that holds them, through <deleted> and through
       the <file> parts of one annex), and at least one level with that eId is in <deleted>. The
       parent of a level is the nearest level before it in its container that has a smaller depth
       (annex levels are flat). The place of a level is the eIds of its parent, the parent of its
       parent, and so on, and of its container. The levels at one place, the keeping place, keep the
       eId. If a level without a parent level has the eId, its place is the keeping place; else the
       place of the first level is. Each other level gets the eId of its nearest parent that has a
       label (not level_1), then the last segment of the eId; if that eId is taken, or if a level at
       a different place gets it also, the eId of its parent, as the first pass does. The eIds that
       hang off it follow it, in its element and in what comes after it in its container up to the
       next level that is not deeper. Live point 8 of the example becomes anx/pnt_12/pnt_8. If a
       new eId is the eId of an element that had a different eId, no level of the group moves. -->
  <xsl:mode name="f:levels" on-no-match="shallow-copy" on-multiple-match="fail"/>

  <xsl:key name="f:eid-holder" match="*[@eId]" use="@eId"/>

  <xsl:function name="f:levels" as="document-node()">
    <xsl:param name="text" as="document-node()"/>
    <xsl:variable name="levels" as="element(lt:occurrence)*" select="$text//lt:occurrence[@kind = 'level']"/>
    <xsl:variable name="up" as="map(xs:string, element(lt:occurrence))" select="f:levels-above($levels)"/>
    <xsl:variable name="eids" as="map(xs:string, xs:string)" select="f:moved-eids($text, f:moving-levels($levels, $up), (), $up)"/>
    <xsl:choose>
      <xsl:when test="map:size($eids) = 0">
        <xsl:sequence select="$text"/>
      </xsl:when>
      <xsl:otherwise>
        <xsl:document>
          <xsl:apply-templates select="$text/node()" mode="f:levels">
            <xsl:with-param name="eids" as="map(xs:string, xs:string)" select="$eids" tunnel="yes"/>
          </xsl:apply-templates>
        </xsl:document>
      </xsl:otherwise>
    </xsl:choose>
  </xsl:function>

  <xsl:template match="@eId" mode="f:levels">
    <xsl:param name="eids" as="map(xs:string, xs:string)" tunnel="yes"/>
    <xsl:attribute name="eId" select="($eids(generate-id(..)), string(.))[1]"/>
  </xsl:template>

  <!-- what holds a level: its parent element, through <deleted> and through the <file> parts of
       one annex -->
  <xsl:function name="f:level-container" as="element()">
    <xsl:param name="level" as="element(lt:occurrence)"/>
    <xsl:sequence select="$level/ancestor::*[not(self::lt:deleted or self::lt:file)][1]"/>
  </xsl:function>

  <!-- the children of an element, through <deleted> and <file> -->
  <xsl:function name="f:flat-children" as="element()*">
    <xsl:param name="e" as="element()"/>
    <xsl:sequence select="$e/* ! (if (self::lt:deleted or self::lt:file) then f:flat-children(.) else .)"/>
  </xsl:function>

  <!-- for each child of a container that comes after a level, by generate-id: the level above it.
       For a level, its parent level; for anything else, the last level before it. One walk per
       container, with the levels that can hold the next child as a stack (each one deeper than the
       one before it) -->
  <xsl:function name="f:levels-above" as="map(xs:string, element(lt:occurrence))">
    <xsl:param name="levels" as="element(lt:occurrence)*"/>
    <xsl:variable name="per-container" as="map(xs:string, element(lt:occurrence))*">
      <xsl:for-each-group select="$levels" group-by="generate-id(f:level-container(.))">
        <xsl:sequence select="fold-left(f:flat-children(f:level-container(.)), map {'stack': (), 'up': map {}}, f:level-step#2)?up"/>
      </xsl:for-each-group>
    </xsl:variable>
    <xsl:sequence select="map:merge($per-container)"/>
  </xsl:function>

  <xsl:function name="f:level-step" as="map(*)">
    <xsl:param name="walk" as="map(*)"/>
    <xsl:param name="child" as="element()"/>
    <xsl:variable name="level" as="element(lt:occurrence)?" select="$child[self::lt:occurrence[@kind = 'level']]"/>
    <xsl:variable name="stack" as="element(lt:occurrence)*" select="
        if ($level) then $walk?stack[xs:integer(@depth) lt xs:integer($level/@depth)] else $walk?stack"/>
    <xsl:sequence select="map {
        'stack': ($stack, $level),
        'up': if (exists($stack)) then map:put($walk?up, generate-id($child), $stack[last()]) else $walk?up}"/>
  </xsl:function>

  <!-- the levels above an element in its container, the nearest first -->
  <xsl:function name="f:levels-up" as="element(lt:occurrence)*">
    <xsl:param name="e" as="element()"/>
    <xsl:param name="up" as="map(xs:string, element(lt:occurrence))"/>
    <xsl:sequence select="$up(generate-id($e)) ! (., f:levels-up(., $up))"/>
  </xsl:function>

  <!-- the parent of a level: its parent level, else the nearest element above it with an eId -->
  <xsl:function name="f:level-parent" as="element()?">
    <xsl:param name="level" as="element(lt:occurrence)"/>
    <xsl:param name="up" as="map(xs:string, element(lt:occurrence))"/>
    <xsl:sequence select="($up(generate-id($level)), $level/ancestor::*[@eId][1])[1]"/>
  </xsl:function>

  <xsl:function name="f:level-place" as="xs:string">
    <xsl:param name="level" as="element(lt:occurrence)"/>
    <xsl:param name="up" as="map(xs:string, element(lt:occurrence))"/>
    <xsl:sequence select="string-join((f:levels-up($level, $up), $level/ancestor::*[@eId][1])/@eId, ' ')"/>
  </xsl:function>

  <!-- the levels of one container that share one eId -->
  <xsl:function name="f:level-group" as="xs:string">
    <xsl:param name="level" as="element(lt:occurrence)"/>
    <xsl:sequence select="generate-id(f:level-container($level)) || ' ' || $level/@eId"/>
  </xsl:function>

  <!-- the levels that share an eId with a deleted level in their container, and are not at the
       keeping place -->
  <xsl:function name="f:moving-levels" as="element(lt:occurrence)*">
    <xsl:param name="levels" as="element(lt:occurrence)*"/>
    <xsl:param name="up" as="map(xs:string, element(lt:occurrence))"/>
    <xsl:for-each-group select="$levels" group-by="f:level-group(.)">
      <xsl:if test="count(current-group()) gt 1 and exists(current-group()/ancestor::lt:deleted)">
        <xsl:variable name="first" as="element(lt:occurrence)" select="(current-group()[not(map:contains($up, generate-id(.)))], current-group())[1]"/>
        <xsl:variable name="keeping" as="xs:string" select="f:level-place($first, $up)"/>
        <xsl:sequence select="current-group()[f:level-place(., $up) ne $keeping]"/>
      </xsl:if>
    </xsl:for-each-group>
  </xsl:function>

  <!-- the new eIds, by generate-id. A level whose new eId is the eId of an element that had a
       different eId hangs off its parent in the next try; if it does that already, or if an eId
       under it clashes, the next try is without its group. A new eId that is equal to the level's
       own eId is no move, so the level also hangs off its parent in the next try. Levels at
       different places that get one new eId are different provisions: each of them hangs off its
       parent in the next try, as the first pass does when a label is taken. A group is cancelled
       only in a try where no level falls back to its parent, because a clash can come from a level
       above that falls back -->
  <xsl:function name="f:moved-eids" as="map(xs:string, xs:string)">
    <xsl:param name="text" as="document-node()"/>
    <xsl:param name="moving" as="element(lt:occurrence)*"/>
    <xsl:param name="on-parent" as="xs:string*"/>
    <xsl:param name="up" as="map(xs:string, element(lt:occurrence))"/>
    <xsl:variable name="moves" as="map(xs:string, map(*))" select="f:moves($moving, $on-parent, $up)"/>
    <xsl:variable name="clashes" as="map(*)*">
      <xsl:for-each-group select="$moves?*" group-by="?eId">
        <xsl:variable name="levels" as="map(*)*" select="current-group()[exists(?place)]"/>
        <xsl:choose>
          <xsl:when test="count(distinct-values(current-group()?element/@eId)) gt 1
                          or exists(key('f:eid-holder', current-grouping-key(), $text)[not(map:contains($moves, generate-id(.)))])">
            <xsl:sequence select="current-group()"/>
          </xsl:when>
          <xsl:when test="count(distinct-values($levels?place)) gt 1">
            <xsl:sequence select="if (exists($levels[?can-hang-off-parent])) then $levels[?can-hang-off-parent] else $levels"/>
          </xsl:when>
        </xsl:choose>
      </xsl:for-each-group>
    </xsl:variable>
    <xsl:variable name="to-parent" as="xs:string*" select="$clashes[?can-hang-off-parent] ! generate-id(?element)"/>
    <xsl:variable name="cancelled" as="xs:string*" select="if (exists($to-parent)) then () else $clashes ! ?group"/>
    <xsl:sequence select="
        if (exists($clashes)) then f:moved-eids($text, $moving[not(f:level-group(.) = $cancelled)], ($on-parent, $to-parent), $up)
        else map:merge(map:keys($moves) ! map {.: $moves(.)?eId})"/>
  </xsl:function>

  <!-- each element whose eId changes, by generate-id: its new eId, the group of the level that
       moves it, and whether it can still hang off its parent instead. In document order, so that
       the new eId of a parent is there before its children need it -->
  <xsl:function name="f:moves" as="map(xs:string, map(*))">
    <xsl:param name="moving" as="element(lt:occurrence)*"/>
    <xsl:param name="on-parent" as="xs:string*"/>
    <xsl:param name="up" as="map(xs:string, element(lt:occurrence))"/>
    <xsl:variable name="eids" as="map(xs:string, xs:boolean)" select="map:merge(distinct-values($moving/@eId ! string(.)) ! map {.: true()})"/>
    <xsl:variable name="ids" as="map(xs:string, xs:boolean)" select="map:merge($moving ! map {generate-id(.): true()})"/>
    <xsl:variable name="candidates" as="element()*" select="
        if (empty($moving)) then ()
        else ($moving | root($moving[1])//*[@eId][some $base in f:eid-bases(@eId) satisfies map:contains($eids, $base)])"/>
    <xsl:sequence select="fold-left($candidates, map {}, function ($moves as map(xs:string, map(*)), $e as element()) as map(xs:string, map(*)) {
        let $move := if (map:contains($ids, generate-id($e))) then f:moved-level($e, generate-id($e) = $on-parent, $up, $moves)
                     else f:moved-by-level($e, $up, $moves)
        return if (exists($move)) then map:put($moves, generate-id($e), $move) else $moves})"/>
  </xsl:function>

  <!-- the eIds that an eId hangs off: anx/pnt_8 and anx for anx/pnt_8/pnt_1 -->
  <xsl:function name="f:eid-bases" as="xs:string*">
    <xsl:param name="eid" as="xs:string"/>
    <xsl:variable name="segments" as="xs:string+" select="tokenize($eid, '/')"/>
    <xsl:sequence select="(1 to count($segments) - 1) ! string-join(subsequence($segments, 1, .), '/')"/>
  </xsl:function>

  <!-- a level that moves: the new eId of its nearest parent with a label (or of its parent), then
       its last segment -->
  <xsl:function name="f:moved-level" as="map(*)">
    <xsl:param name="level" as="element(lt:occurrence)"/>
    <xsl:param name="on-parent" as="xs:boolean"/>
    <xsl:param name="up" as="map(xs:string, element(lt:occurrence))"/>
    <xsl:param name="moves" as="map(xs:string, map(*))"/>
    <xsl:variable name="parent" as="element()?" select="f:level-parent($level, $up)"/>
    <xsl:variable name="labelled" as="element()?" select="(f:levels-up($level, $up)[not(matches(f:eid-segment(@eId), '^level_[0-9]+$'))][1], $parent)[1]"/>
    <xsl:variable name="base" as="element()?" select="if ($on-parent) then $parent else $labelled"/>
    <xsl:sequence select="map {
        'element': $level,
        'eId': f:eid(($moves(generate-id($base))?eId, $base/@eId)[1], f:eid-segment($level/@eId), ()),
        'group': f:level-group($level),
        'place': f:level-place($level, $up),
        'can-hang-off-parent': not($on-parent) and not($labelled is $parent)}"/>
  </xsl:function>

  <!-- an element whose eId hangs off a level that moved, inside the element of that level or after
       it in its container: its eId under the new eId of that level -->
  <xsl:function name="f:moved-by-level" as="map(*)?">
    <xsl:param name="e" as="element()"/>
    <xsl:param name="up" as="map(xs:string, element(lt:occurrence))"/>
    <xsl:param name="moves" as="map(xs:string, map(*))"/>
    <xsl:variable name="level" as="element(lt:occurrence)?" select="f:holding-levels($e, $up)
        [starts-with($e/@eId, @eId || '/')][map:contains($moves, generate-id(.))][1]"/>
    <xsl:sequence select="$level ! map {
        'element': $e,
        'eId': $moves(generate-id(.))?eId || substring($e/@eId, string-length(@eId) + 1),
        'group': $moves(generate-id(.))?group,
        'can-hang-off-parent': false()}"/>
  </xsl:function>

  <!-- the levels that hold an element, the nearest first: the levels it is in, and the levels
       above it and above each of them in their containers -->
  <xsl:function name="f:holding-levels" as="element(lt:occurrence)*">
    <xsl:param name="e" as="element()"/>
    <xsl:param name="up" as="map(xs:string, element(lt:occurrence))"/>
    <xsl:sequence select="reverse($e/ancestor-or-self::*) ! (.[not(. is $e)][self::lt:occurrence[@kind = 'level']], f:levels-up(., $up))"/>
  </xsl:function>

  <!-- ============================================================ labels the source repeats -->

  <!-- Where the published text gives one label twice under one parent (Annex XI points 1., 2., 2.),
       the occurrences keep the label, and so share their eId, as published; they are marked ambiguous, which
       legal-text.sch allows. A shared eId without that (no label, or different labels) is a
       converter error. -->
  <xsl:mode name="f:ambiguity" on-no-match="shallow-copy" on-multiple-match="fail"/>

  <!-- occurrences and quoted structures: a quotation in an occurrence the source repeats shares its eId too -->
  <xsl:key name="f:live-occurrence" match="(lt:occurrence | lt:quotedStructure)[not(ancestor::lt:deleted)]" use="@eId"/>

  <xsl:template match="(lt:occurrence | lt:quotedStructure)[not(ancestor::lt:deleted)][f:ambiguous(.)]" mode="f:ambiguity">
    <xsl:copy>
      <xsl:apply-templates select="@*" mode="#current"/>
      <xsl:attribute name="ambiguous" select="true()"/>
      <xsl:apply-templates select="node()" mode="#current"/>
    </xsl:copy>
  </xsl:template>

  <!-- an occurrence shares its eId because the source repeats its label in one sequence (the same list,
       article or annex: copies in two lists are two sequences, which the eIds must tell apart), or
       because its parent's eId is shared that way: then its own (pnt_2/pnt_a under both points 2) is
       too -->
  <xsl:function name="f:ambiguous" as="xs:boolean">
    <xsl:param name="occurrence" as="element()"/>
    <xsl:variable name="copies" as="element()+" select="key('f:live-occurrence', $occurrence/@eId, root($occurrence))"/>
    <xsl:sequence select="count($copies) gt 1 and (
        (f:printed-label($occurrence) != ''
         and (every $c in $copies satisfies f:printed-label($c) = f:printed-label($occurrence)
              and f:sequence($c) is f:sequence($occurrence)))
        or (every $c in $copies satisfies f:occurrence-parent($c)[self::lt:occurrence or self::lt:quotedStructure][f:ambiguous(.)])
        or f:eid-parents-ambiguous($occurrence))"/>
  </xsl:function>

  <!-- the occurrences whose eId this one's extends (a flat annex level's parent level isn't its XML
       parent): shared, all marked ambiguous, so this one's eId is shared through them -->
  <xsl:function name="f:eid-parents-ambiguous" as="xs:boolean">
    <xsl:param name="occurrence" as="element()"/>
    <xsl:variable name="parent-eid" as="xs:string?" select="f:eid-base($occurrence/@eId)"/>
    <xsl:variable name="parents" as="element()*" select="$parent-eid ! key('f:live-occurrence', ., root($occurrence))"/>
    <xsl:sequence select="count($parents) gt 1 and (every $p in $parents satisfies f:ambiguous($p))"/>
  </xsl:function>

  <!-- the label's letters and digits: print that differs only in spacing, punctuation or case is
       the same label (Article 2 and Article2, 1) and 1.); for an article, an annex, or a division whose kind
       the EU subdivision table named, its kind and number, in any language (CHAPTER I and CAPÍTULO I,
       Article 2 and Artículo 2 of a text printed in two) -->
  <xsl:function name="f:printed-label" as="xs:string">
    <xsl:param name="occurrence" as="element()"/>
    <xsl:variable name="segment" as="xs:string" select="f:eid-segment($occurrence/@eId)"/>
    <xsl:sequence select="
        if (($occurrence/@kind = 'division' and f:eid-abbr($occurrence/@eId) = ($f:division-codes ! lower-case(.)) or $occurrence/@kind = ('article', 'annex'))
            and exists($occurrence/lt:num) and not(starts-with($segment, 'art_unnumbered'))) then $segment
        else lower-case(replace(string-join($occurrence/lt:num//@v), '[^\p{L}\p{N}]', ''))"/>
  </xsl:function>

  <!-- the sequence an occurrence is numbered in: its parent, through divisions, which group occurrences without
       adding to their eIds (articles act-wide, recitals preamble-wide); a list is a sequence of its own -->
  <xsl:function name="f:sequence" as="node()">
    <xsl:param name="occurrence" as="element()"/>
    <xsl:sequence select="$occurrence/ancestor::*[not(self::lt:occurrence[@kind = 'division'])][1]"/>
  </xsl:function>

  <xsl:function name="f:occurrence-parent" as="node()">
    <xsl:param name="occurrence" as="element()"/>
    <xsl:sequence select="($occurrence/ancestor::*[@eId][1], root($occurrence))[1]"/>
  </xsl:function>

  <!-- ============================================================ the outline -->

  <!-- An occurrence with a title has its title's rank in the text's outline: 1 the outermost, a title under
       another one deeper. A title is an article's, an annex's, a division's, a letter's or an attached
       document's label and heading, or an annex level's heading or label line (PART 2); not a
       point's, a paragraph's or a recital's number, nor a definition's term. A text an amendment
       quotes is under the occurrence quoting it. -->
  <xsl:mode name="f:outline" on-no-match="shallow-copy" on-multiple-match="fail"/>

  <xsl:template match="lt:occurrence[f:titled(.)]" mode="f:outline">
    <xsl:copy>
      <xsl:apply-templates select="@*" mode="#current"/>
      <xsl:attribute name="rank" select="f:rank(.)"/>
      <xsl:apply-templates select="node()" mode="#current"/>
    </xsl:copy>
  </xsl:template>

  <xsl:function name="f:titled" as="xs:boolean" cache="yes">
    <xsl:param name="occurrence" as="element(lt:occurrence)"/>
    <xsl:sequence select="
        $occurrence/@kind = ('division', 'subdivision', 'article', 'annex', 'attachment', 'letter') and exists($occurrence/(lt:num | lt:heading))
        or $occurrence/@kind = 'level' and exists($occurrence/lt:heading | $occurrence[not(xs:boolean(@numbered))]/lt:num)"/>
  </xsl:function>

  <xsl:function name="f:rank" as="xs:integer" cache="yes">
    <xsl:param name="occurrence" as="element(lt:occurrence)"/>
    <xsl:sequence select="(f:outer($occurrence) ! (f:rank(.) + 1), 1)[1]"/>
  </xsl:function>

  <!-- the occurrence with a title this one's is under: an annex level's, the nearest level before it the
       source nests less deep (annex levels are flat), else its parent's; anything else's, its
       nearest titled ancestor's -->
  <xsl:function name="f:outer" as="element(lt:occurrence)?">
    <xsl:param name="occurrence" as="element(lt:occurrence)"/>
    <xsl:variable name="scope" as="element()?" select="($occurrence/ancestor::lt:occurrence[1], $occurrence/ancestor::lt:body[1], root($occurrence)/*)[1]"/>
    <xsl:variable name="enclosing" as="element(lt:occurrence)?" select="
        ($occurrence[@kind = 'level'] ! ($scope//lt:occurrence[@kind = 'level'][. &lt;&lt; $occurrence][xs:integer(@depth) lt xs:integer($occurrence/@depth)])[last()],
         $occurrence/ancestor::lt:occurrence[1])[1]"/>
    <xsl:sequence select="$enclosing[f:titled(.)], $enclosing[not(f:titled(.))] ! f:outer(.)"/>
  </xsl:function>

  <!-- documents and, recursively, the Formex documents they include (INCL.ELEMENT TYPE="FORMEX.DOC") -->
  <xsl:function name="f:with-included" as="element()*">
    <xsl:param name="docs" as="element()*"/>
    <xsl:variable name="included" as="element()*" select="$docs//INCL.ELEMENT[@TYPE = 'FORMEX.DOC']/doc(resolve-uri(@FILEREF, base-uri(.)))/*"/>
    <xsl:sequence select="$docs, if (exists($included)) then f:with-included($included) else ()"/>
  </xsl:function>

  <!-- what a document holds besides the parts the legal text takes from it elsewhere: its
       metadata, title, preamble, enacting terms, closing, annexes, letters and attached documents.
       It goes into the body, where anything unexpected fails. -->
  <xsl:function name="f:document-rest" as="element()*">
    <xsl:param name="act" as="element()"/>
    <xsl:param name="doc" as="element()"/>
    <xsl:param name="content" as="element()"/>
    <xsl:sequence select="($act | $doc | $content)/* except (
        $doc, $content, $act/(INFO.CONSLEG | INFO.PROD), ($doc | $content)/(BIB.INSTANCE | FAM.COMP | CONS.DOC.GEN),
        $content/(TITLE[1] | PREAMBLE | ENACTING.TERMS | CONTENTS | CONTENTS.CORR | ACT.GEN | FINAL
                  | CONS.ANNEX | CONS.DOC.GEN | COLL.LETTERS))"/>
  </xsl:function>

  <xsl:function name="f:formex-version" as="xs:string">
    <xsl:param name="e" as="element()"/>
    <xsl:sequence select="replace($e/@xsi:noNamespaceSchemaLocation, '^.*formex-([^-/]+)-\d+\.xd$', '$1')"/>
  </xsl:function>

  <!-- the number in the series of a document the OJ published on its own (from October 2023): the
       OJ reference's NO.DOC, 2026/449 for OJ L, 2026/449. Not the NO.DOC beside it in BIB.INSTANCE,
       the act's own number. -->
  <xsl:function name="f:oj-document" as="xs:string?">
    <xsl:param name="ref" as="element()?"/>
    <xsl:sequence select="$ref/NO.DOC[@TYPE = 'OJ'][normalize-space(YEAR) and normalize-space(NO.CURRENT)]
                          ! (normalize-space(YEAR) || '/' || normalize-space(NO.CURRENT))"/>
  </xsl:function>

  <xsl:function name="f:publication" as="element()?">
    <xsl:param name="series" as="xs:string?"/>
    <xsl:param name="number" as="xs:string?"/>
    <xsl:param name="date" as="xs:string?"/>
    <xsl:param name="page" as="xs:string?"/>
    <!-- a C-series document's number, printed above its title: (2004/C 88 E/0748) -->
    <xsl:param name="document" as="xs:string?"/>
    <xsl:if test="normalize-space($series)">
      <publication series="{normalize-space($series)}">
        <xsl:if test="normalize-space($number)">
          <xsl:attribute name="number" select="replace(normalize-space($number), '^0+', '')"/>
        </xsl:if>
        <xsl:sequence select="f:date-attribute('date', $date)"/>
        <xsl:if test="normalize-space($page)">
          <xsl:attribute name="page" select="normalize-space($page)"/>
        </xsl:if>
        <xsl:if test="normalize-space($document)">
          <xsl:attribute name="document" select="replace(normalize-space($document), '^\((.*)\)$', '$1')"/>
        </xsl:if>
      </publication>
    </xsl:if>
  </xsl:function>

  <!-- ============================================================ preface -->

  <!-- the long title, split by position as AKN4EU does: type and number, date, purpose -->
  <xsl:template match="TITLE">
    <preface>
      <xsl:apply-templates select="." mode="f:long-title"/>
    </preface>
  </xsl:template>

  <!-- a long title, the act's own or, in a consolidation's list of the acts it integrates, an
       amending act's or a corrigendum's -->
  <xsl:mode name="f:long-title" on-no-match="fail" on-multiple-match="fail"/>

  <xsl:template match="TITLE" mode="f:long-title">
    <xsl:param name="outer-title" as="element(TITLE)?" tunnel="yes"/>
    <longTitle>
      <xsl:for-each select="$outer-title/TI/(P | LIST | NP)">
        <p>
          <xsl:call-template name="f:inlines">
            <xsl:with-param name="nodes" as="node()*" select="node()"/>
          </xsl:call-template>
        </p>
      </xsl:for-each>
      <xsl:for-each select="TI/(P | LIST | NP)">
          <xsl:choose>
            <!-- a line that is a list or a numbered paragraph, or holds a table (a corrigendum's
                 title): its blocks -->
            <xsl:when test="self::LIST or self::NP or f:has-blocks(node())">
              <xsl:call-template name="f:blocks">
                <xsl:with-param name="nodes" as="node()*" select="."/>
              </xsl:call-template>
            </xsl:when>
            <xsl:otherwise>
              <p>
                <xsl:choose>
                  <xsl:when test="position() = 1 and node()[1][self::HT]">
                    <docType>
                      <xsl:call-template name="f:inlines">
                        <xsl:with-param name="nodes" as="node()*" select="node()[1]"/>
                      </xsl:call-template>
                    </docType>
                    <xsl:variable name="rest" as="node()*" select="node()[position() gt 1]"/>
                    <xsl:if test="matches(string-join($rest ! string()), '^\s')">
                      <t v=" "/>
                    </xsl:if>
                    <!-- the number and what follows on the line, with its emphasis -->
                    <xsl:variable name="number" as="element()*">
                      <xsl:call-template name="f:inlines">
                        <xsl:with-param name="nodes" as="node()*" select="$rest"/>
                      </xsl:call-template>
                    </xsl:variable>
                    <docNumber>
                      <xsl:sequence select="f:trim-start($number)"/>
                    </docNumber>
                  </xsl:when>
                  <xsl:when test="position() = 2 and count(DATE) = 1">
                    <xsl:for-each-group select="node()" group-adjacent="exists(self::DATE)">
                      <xsl:choose>
                        <xsl:when test="current-grouping-key()">
                          <docDate>
                            <xsl:sequence select="f:date-attribute('date', @ISO)"/>
                            <xsl:call-template name="f:inlines">
                              <xsl:with-param name="nodes" as="node()*" select="node()"/>
                            </xsl:call-template>
                          </docDate>
                        </xsl:when>
                        <xsl:otherwise>
                          <xsl:call-template name="f:inlines">
                            <xsl:with-param name="nodes" as="node()*" select="current-group()"/>
                          </xsl:call-template>
                        </xsl:otherwise>
                      </xsl:choose>
                    </xsl:for-each-group>
                  </xsl:when>
                  <xsl:when test="position() = 3">
                    <docPurpose>
                      <xsl:call-template name="f:inlines">
                        <xsl:with-param name="nodes" as="node()*" select="node()"/>
                      </xsl:call-template>
                    </docPurpose>
                  </xsl:when>
                  <xsl:otherwise>
                    <xsl:call-template name="f:inlines">
                      <xsl:with-param name="nodes" as="node()*" select="node()"/>
                    </xsl:call-template>
                  </xsl:otherwise>
                </xsl:choose>
              </p>
            </xsl:otherwise>
          </xsl:choose>
        </xsl:for-each>
        <!-- a subtitle ("on products excluded from the scope of the Agreement …") -->
        <xsl:for-each select="STI/P">
          <p>
            <xsl:call-template name="f:inlines">
              <xsl:with-param name="nodes" as="node()*" select="node()"/>
            </xsl:call-template>
          </p>
        </xsl:for-each>
        <!-- NO.DOC.C goes into the publication data -->
        <xsl:apply-templates select="node() except (TI | STI), TI/(node() except (P | LIST | NP | NO.DOC.C)), STI/(node() except P)" mode="unexpected"/>
      </longTitle>
  </xsl:template>

  <!-- ============================================================ preamble -->

  <xsl:template match="PREAMBLE">
    <xsl:if test="normalize-space(.) or GR.VISA or GR.CONSID">
      <preamble eId="pbl_1">
        <xsl:apply-templates select="*"/>
      </preamble>
    </xsl:if>
  </xsl:template>

  <!-- text of a preamble outside formulas, citations and recitals; an agreement's full powers (the
       plenipotentiaries the parties designated) -->
  <xsl:template match="PREAMBLE/(P | NP | LIST | TBL | FULL.POWER)">
    <xsl:call-template name="f:blocks">
      <xsl:with-param name="nodes" as="node()*" select="."/>
    </xsl:call-template>
  </xsl:template>

  <xsl:template match="PREAMBLE.INIT | PREAMBLE.FINAL">
    <xsl:if test="normalize-space()">
      <formula name="{if (self::PREAMBLE.INIT) then 'actingEntity' else 'enactingFormula'}">
        <xsl:call-template name="f:blocks">
          <xsl:with-param name="nodes" as="node()*" select="node()"/>
        </xsl:call-template>
      </formula>
    </xsl:if>
  </xsl:template>

  <xsl:template match="GR.VISA">
    <citations>
      <xsl:if test="GR.VISA.INIT">
        <intro>
          <xsl:call-template name="f:blocks">
            <xsl:with-param name="nodes" as="node()*" select="GR.VISA.INIT/node()"/>
          </xsl:call-template>
        </intro>
      </xsl:if>
      <xsl:apply-templates select="node() except (GR.VISA.INIT | VISA)" mode="unexpected"/>
      <!-- citations are numbered through the preamble, which can have several groups of them -->
      <xsl:variable name="before" as="xs:integer" select="count(preceding-sibling::GR.VISA/VISA)"/>
      <xsl:for-each select="VISA">
        <xsl:variable name="m" as="processing-instruction()*" select="f:new-tags(., ())"/>
        <xsl:variable name="eid" as="xs:string" select="f:eid('pbl_1', 'cit', string($before + position()))"/>
        <xsl:variable name="occurrence" as="element()">
          <occurrence eId="{$eid}" kind="citation">
            <xsl:sequence select="f:tags($m)"/>
            <xsl:call-template name="f:blocks">
              <xsl:with-param name="nodes" as="node()*" select="node()"/>
              <xsl:with-param name="base" as="xs:string?" select="$eid" tunnel="yes"/>
              <xsl:with-param name="ctx" as="xs:string*" select="f:ids($m)" tunnel="yes"/>
            </xsl:call-template>
          </occurrence>
        </xsl:variable>
        <xsl:sequence select="f:wrap-deleted($m, $occurrence)"/>
      </xsl:for-each>
    </citations>
  </xsl:template>

  <!-- a GR.CONSID with no recital, only its opening words (a Parliament resolution: "having regard
       to Rules 94 and 96 …"): those words, as the preamble's text -->
  <xsl:template match="GR.CONSID[not(CONSID | DIV.CONSID | LIST)]">
    <xsl:call-template name="f:blocks">
      <xsl:with-param name="nodes" as="node()*" select="GR.CONSID.INIT/node()"/>
    </xsl:call-template>
    <xsl:apply-templates select="node() except GR.CONSID.INIT" mode="unexpected"/>
  </xsl:template>

  <xsl:template match="GR.CONSID">
    <recitals>
      <!-- the opening words; 01.01 can put them inside the first CONSID, before its group -->
      <xsl:variable name="init" as="element(GR.CONSID.INIT)?" select="(GR.CONSID.INIT, CONSID[1][not(NP)]/GR.CONSID.INIT)[1]"/>
      <!-- unnumbered CONSIDs before the first numbered recital: "Whereas:" written as a recital -->
      <xsl:variable name="leading" as="element(CONSID)*" select="CONSID[f:leads-recitals(.)]"/>
      <xsl:if test="$init or $leading">
        <intro>
          <xsl:call-template name="f:blocks">
            <xsl:with-param name="nodes" as="node()*" select="$init/node(), $leading/node()"/>
          </xsl:call-template>
        </intro>
      </xsl:if>
      <xsl:apply-templates select="node() except GR.CONSID.INIT" mode="recital">
        <xsl:with-param name="init" as="element(GR.CONSID.INIT)?" select="$init" tunnel="yes"/>
      </xsl:apply-templates>
    </recitals>
  </xsl:template>

  <!-- Among numbered recitals, an unnumbered CONSID is no recital of its own: one after a numbered
       recital of its group continues it (a further paragraph, a table) and is part of it; one that
       starts a group, or the recitals, before any of their numbered ones (also those in sub-groups),
       opens it ("Whereas:", a group's own words), as is one alone in a group of a preamble whose
       recitals are numbered elsewhere. Only where all of a preamble's recitals are unnumbered are they
       numbered by position. -->
  <xsl:function name="f:numbered-recital" as="xs:boolean">
    <xsl:param name="consid" as="element()"/>
    <xsl:sequence select="exists($consid/NP[1]/NO.P[f:label(.) != ''])"/>
  </xsl:function>

  <xsl:function name="f:unnumbered-consid" as="xs:boolean">
    <xsl:param name="consid" as="element()"/>
    <xsl:sequence select="exists($consid/self::CONSID[not(f:numbered-recital(.))][not(DIV.CONSID | GR.CONSID.INIT)])"/>
  </xsl:function>

  <xsl:function name="f:continues-recital" as="xs:boolean">
    <xsl:param name="consid" as="element()"/>
    <xsl:sequence select="f:unnumbered-consid($consid) and exists($consid/preceding-sibling::CONSID[f:numbered-recital(.)])"/>
  </xsl:function>

  <!-- an unnumbered CONSID in a group, with nothing numbered before it there, in a preamble that
       numbers its recitals: the group's text -->
  <xsl:function name="f:group-text" as="xs:boolean">
    <xsl:param name="consid" as="element()"/>
    <xsl:sequence select="f:unnumbered-consid($consid) and exists($consid/parent::DIV.CONSID)
        and empty($consid/preceding-sibling::CONSID[f:numbered-recital(.)])
        and exists($consid/ancestor::GR.CONSID[1]//CONSID[f:numbered-recital(.)])"/>
  </xsl:function>

  <xsl:function name="f:leads-recitals" as="xs:boolean">
    <xsl:param name="consid" as="element()"/>
    <xsl:sequence select="f:unnumbered-consid($consid) and empty($consid/preceding-sibling::CONSID[f:numbered-recital(.)])
                          and exists($consid/following-sibling::*/descendant-or-self::CONSID[f:numbered-recital(.)])"/>
  </xsl:function>

  <!-- a recital (CONSID; an ITEM where the recitals are a LIST). Its eId is its number, preamble-wide
       also inside groups: pbl_1/rct_12. A recital of two numbered NP takes the first number. -->
  <xsl:template match="CONSID | GR.CONSID/LIST/ITEM" mode="recital">
    <!-- a continuation is part of the recital before it; opening words of the recitals are their
         intro, of a group's recitals the group's text -->
    <xsl:choose>
      <xsl:when test="f:leads-recitals(.) or f:group-text(.)">
        <xsl:if test="not(parent::GR.CONSID)">
          <xsl:call-template name="f:blocks">
            <xsl:with-param name="nodes" as="node()*" select="node()"/>
          </xsl:call-template>
        </xsl:if>
      </xsl:when>
      <xsl:when test="not(f:continues-recital(.))">
        <xsl:call-template name="f:recital"/>
      </xsl:when>
    </xsl:choose>
  </xsl:template>

  <xsl:template name="f:recital">
    <xsl:param name="ctx" as="xs:string*" tunnel="yes"/>
    <xsl:variable name="number" as="element(NO.P)?" select="NP[1]/NO.P"/>
    <xsl:variable name="next" as="element(CONSID)?" select="following-sibling::CONSID[f:numbered-recital(.)][1]"/>
    <xsl:variable name="continued" as="element(CONSID)*" select="
        if (f:numbered-recital(.)) then following-sibling::CONSID[f:continues-recital(.)][empty($next) or . &lt;&lt; $next] else ()"/>
    <xsl:variable name="eid" as="xs:string" select="f:eid('pbl_1', 'rct', (f:label($number)[. != ''], string(f:recital-position(.)))[1])"/>
    <xsl:variable name="m" as="processing-instruction()*" select="f:new-tags(., $ctx)"/>
    <xsl:variable name="occurrence" as="element()">
      <occurrence eId="{$eid}" kind="recital">
        <xsl:sequence select="f:tags($m)"/>
        <xsl:if test="$number">
          <num>
            <xsl:call-template name="f:inlines">
              <xsl:with-param name="nodes" as="node()*" select="$number/node()"/>
              <xsl:with-param name="ctx" as="xs:string*" select="($ctx, f:ids($m))" tunnel="yes"/>
            </xsl:call-template>
          </num>
        </xsl:if>
        <xsl:call-template name="f:blocks">
          <xsl:with-param name="nodes" as="node()*" select="NP[1]/TXT/node(), NP[1]/(node() except ($number, TXT)), node() except NP[1], $continued/node()"/>
          <xsl:with-param name="base" as="xs:string?" select="$eid" tunnel="yes"/>
          <!-- levels a recital holds (a list of headed sections) hang off it: pbl_1/rct_12/level_1 -->
          <xsl:with-param name="levels" as="map(*)" select="map{'base': $eid, 'ctx': ($ctx, f:ids($m))}" tunnel="yes"/>
          <xsl:with-param name="ctx" as="xs:string*" select="($ctx, f:ids($m))" tunnel="yes"/>
        </xsl:call-template>
      </occurrence>
    </xsl:variable>
    <xsl:sequence select="f:wrap-deleted($m, $occurrence)"/>
  </xsl:template>

  <!-- recitals grouped under a heading (DIV.CONSID, "A. PROCEDURE"), as divisions group articles:
       occurrence kind="division", eId pbl_1/division_A, nested under the enclosing group -->
  <xsl:template match="DIV.CONSID" mode="recital">
    <xsl:param name="ctx" as="xs:string*" tunnel="yes"/>
    <xsl:param name="groupIntro" as="element(GR.CONSID.INIT)*" select="()"/>
    <xsl:param name="division" as="map(*)?" tunnel="yes"/>
    <xsl:variable name="m" as="processing-instruction()*" select="f:new-tags(., $ctx)"/>
    <xsl:variable name="line" as="element()?" select="TITLE/TI/*[1]"/>
    <xsl:variable name="label" as="xs:string" select="((if ($line/self::NP) then f:label($line/NO.P)
                                         else f:typed-label(string($line), $f:division-codes, .))[. != ''],
                                        string(count(preceding-sibling::DIV.CONSID) + 1))[1]"/>
    <xsl:variable name="eid" as="xs:string" select="f:eid(($division?eid, 'pbl_1')[1], 'division', $label)"/>
    <xsl:variable name="occurrence" as="element()">
      <occurrence eId="{$eid}" kind="division">
        <xsl:sequence select="f:tags($m)"/>
        <xsl:call-template name="f:title">
          <xsl:with-param name="base" as="xs:string?" select="$eid" tunnel="yes"/>
          <xsl:with-param name="title" as="element(TITLE)?" select="TITLE"/>
          <xsl:with-param name="ctx" as="xs:string*" select="($ctx, f:ids($m))" tunnel="yes"/>
        </xsl:call-template>
        <xsl:call-template name="f:blocks">
          <xsl:with-param name="nodes" as="node()*" select="$groupIntro/node()"/>
          <xsl:with-param name="ctx" as="xs:string*" select="($ctx, f:ids($m))" tunnel="yes"/>
          <xsl:with-param name="pending" as="processing-instruction()*" select="()" tunnel="yes"/>
          <xsl:with-param name="base" as="xs:string?" select="$eid" tunnel="yes"/>
        </xsl:call-template>
        <!-- recitals and groups, and between them what the group says besides (a table, a paragraph) -->
        <xsl:for-each-group select="node() except TITLE" group-adjacent="exists(self::CONSID | self::DIV.CONSID)">
          <xsl:choose>
            <xsl:when test="current-grouping-key()">
              <xsl:apply-templates select="current-group()" mode="recital">
                <xsl:with-param name="ctx" as="xs:string*" select="($ctx, f:ids($m))" tunnel="yes"/>
                <xsl:with-param name="division" as="map(*)" select="map{'eid': $eid}" tunnel="yes"/>
              </xsl:apply-templates>
            </xsl:when>
            <xsl:otherwise>
              <xsl:call-template name="f:blocks">
                <xsl:with-param name="nodes" as="node()*" select="current-group()"/>
                <xsl:with-param name="ctx" as="xs:string*" select="($ctx, f:ids($m))" tunnel="yes"/>
                <xsl:with-param name="pending" as="processing-instruction()*" select="()" tunnel="yes"/>
                <xsl:with-param name="base" as="xs:string?" select="$eid" tunnel="yes"/>
              </xsl:call-template>
            </xsl:otherwise>
          </xsl:choose>
        </xsl:for-each-group>
      </occurrence>
    </xsl:variable>
    <xsl:sequence select="f:wrap-deleted($m, $occurrence)"/>
  </xsl:template>

  <!-- a CONSID that only wraps a group (01.01), and recitals written as a LIST: their content; opening
       words in such a CONSID, other than the recitals' own, open its group -->
  <xsl:template match="CONSID[DIV.CONSID][not(NP)] | GR.CONSID/LIST" mode="recital">
    <xsl:param name="init" as="element(GR.CONSID.INIT)?" tunnel="yes"/>
    <xsl:variable name="intro" as="element(GR.CONSID.INIT)*" select="GR.CONSID.INIT except $init"/>
    <xsl:variable name="first-group" as="element(DIV.CONSID)?" select="DIV.CONSID[1]"/>
    <xsl:for-each select="node() except GR.CONSID.INIT">
      <xsl:apply-templates select="." mode="recital">
        <xsl:with-param name="groupIntro" as="element(GR.CONSID.INIT)*" select="if (. is $first-group) then $intro else ()"/>
      </xsl:apply-templates>
    </xsl:for-each>
  </xsl:template>

  <xsl:template match="node()" mode="recital" priority="-1">
    <xsl:apply-templates select="." mode="unexpected"/>
  </xsl:template>

  <!-- an unnumbered recital's position among all the recitals of the preamble -->
  <xsl:function name="f:recital-position" as="xs:integer">
    <xsl:param name="recital" as="element()"/>
    <xsl:sequence select="count($recital/preceding::*[self::CONSID[not(DIV.CONSID)] or self::ITEM[parent::LIST/parent::GR.CONSID]]
                                [ancestor::GR.CONSID is $recital/ancestor::GR.CONSID]) + 1"/>
  </xsl:function>

  <!-- ============================================================ conclusions -->

  <xsl:template match="FINAL">
    <conclusions>
      <xsl:call-template name="f:blocks">
        <xsl:with-param name="nodes" as="node()*" select="node() except SIGNATURE"/>
      </xsl:call-template>
      <xsl:apply-templates select="SIGNATURE"/>
    </conclusions>
  </xsl:template>

  <xsl:template match="SIGNATURE">
    <signature>
      <xsl:if test="PL.DATE">
        <placeAndDate>
          <xsl:call-template name="f:lines">
            <xsl:with-param name="lines" as="element()*" select="PL.DATE/P"/>
          </xsl:call-template>
        </placeAndDate>
      </xsl:if>
      <xsl:apply-templates select="SIGNATORY"/>
      <xsl:apply-templates select="node() except (PL.DATE | SIGNATORY), PL.DATE/(node() except P)" mode="unexpected"/>
    </signature>
  </xsl:template>

  <!-- the lines of a signature block: organisation, role(s), person -->
  <xsl:template match="SIGNATORY">
    <xsl:variable name="lines" as="element(P)*" select="P"/>
    <signatory>
      <xsl:if test="count($lines) ge 2">
        <organization>
          <xsl:call-template name="f:lines">
            <xsl:with-param name="lines" as="element()*" select="$lines[1]"/>
          </xsl:call-template>
        </organization>
      </xsl:if>
      <xsl:if test="count($lines) ge 3">
        <role>
          <xsl:call-template name="f:lines">
            <xsl:with-param name="lines" as="element()*" select="$lines[position() gt 1 and position() lt last()]"/>
          </xsl:call-template>
        </role>
      </xsl:if>
      <xsl:if test="$lines">
        <person>
          <xsl:call-template name="f:lines">
            <xsl:with-param name="lines" as="element()*" select="$lines[last()]"/>
          </xsl:call-template>
        </person>
      </xsl:if>
      <xsl:apply-templates select="node() except P" mode="unexpected"/>
    </signatory>
  </xsl:template>

  <!-- inline content without the whitespace it starts with -->
  <xsl:function name="f:trim-start" as="element()*">
    <xsl:param name="inlines" as="element()*"/>
    <xsl:variable name="first" as="element()?" select="$inlines[1]"/>
    <xsl:choose>
      <xsl:when test="$first/self::lt:t">
        <xsl:variable name="v" as="xs:string" select="replace($first/@v, '^\s+', '')"/>
        <xsl:if test="$v != ''"><t v="{$v}"/></xsl:if>
        <xsl:sequence select="$inlines[position() gt 1]"/>
      </xsl:when>
      <xsl:otherwise>
        <xsl:sequence select="$inlines"/>
      </xsl:otherwise>
    </xsl:choose>
  </xsl:function>

  <!-- ============================================================ footnotes -->

  <xsl:template match="NOTE" mode="footnote">
    <xsl:param name="footnotePrefix" as="xs:string?" tunnel="yes"/>
    <xsl:param name="ctx" as="xs:string*" tunnel="yes"/>
    <footnote eId="{f:footnote-eid(., $footnotePrefix)}" marker="{f:footnote-marker(.)}" kind="{lower-case((@TYPE, 'FOOTNOTE')[1])}">
      <xsl:call-template name="f:blocks">
        <xsl:with-param name="nodes" as="node()*" select="node()"/>
        <xsl:with-param name="ctx" as="xs:string*" select="($ctx, let $b := accumulator-before('f:open'), $a := accumulator-after('f:open') return map:keys($b)[map:contains($a, .)])" tunnel="yes"/>
        <xsl:with-param name="pending" as="processing-instruction()*" select="()" tunnel="yes"/>
        <xsl:with-param name="base" as="xs:string?" select="f:footnote-eid(., $footnotePrefix)" tunnel="yes"/>
      </xsl:call-template>
    </footnote>
  </xsl:template>

</xsl:stylesheet>
