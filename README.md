# PDF Extension for Lucee

[![Java CI](https://github.com/lucee/extension-pdf/actions/workflows/main.yml/badge.svg)](https://github.com/lucee/extension-pdf/actions/workflows/main.yml)

Docs: https://docs.lucee.org/categories/pdf.html

Issues: https://luceeserver.atlassian.net/issues/?jql=labels%20%3D%20PDF


## Build

### Requirements
* [Apache Ant](https://ant.apache.org/)
* Java 8

Run `ant` in the project directory to build.

## PD4ML license (classic engine)

The PDF extension 2.0.x bundles PD4ML v4 for the optional "classic" engine (`this.pdf.type="classic"` or `type="classic"` on `cfdocument`). The default "modern" engine (Flying Saucer) is not affected.

Without a license, PD4ML runs in evaluation mode and adds a watermark to the generated PDF. If you have your own PD4ML v4 license, you can configure it with one of the following options. The first option that is set wins:

| # | Option | Value |
|---|--------|-------|
| 1 | JVM system property `lucee.pdf.pd4ml.license` | the license (activation code) itself, or the path or URL of a `pd4ml.lic` file |
| 2 | Environment variable `LUCEE_PDF_PD4ML_LICENSE` | same as above; if both 1 and 2 are set, the system property wins |
| 3 | File `pd4ml.lic` in the server context directory (`lucee-server/context`) | the content of a PD4ML license file |
| 4 | File `pd4ml.lic` in the web context directory | same as above, only used if none of the options above is set |

Notes:

* The license is looked up the first time the classic engine is used and then kept in memory, so a change needs a restart of the JVM (option 4 is looked up once per web context).
* The license is applied to every PD4ML instance the extension creates.
* The info log (log `application`, topic `PDF`) names the source that was used, for example `PD4ML license applied from system property lucee.pdf.pd4ml.license`. The license itself is never logged.
* If a license is configured but can not be read or is not accepted by PD4ML, a warning naming the source is logged and PDF generation continues in evaluation mode.
* Without any license configured the behaviour is unchanged.
