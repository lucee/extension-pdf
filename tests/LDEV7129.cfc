component extends="org.lucee.cfml.test.LuceeTestCase" labels="pdf" {

	function beforeAll() {
		variables.path = getTempDirectory() & "LDEV7129/";
		variables.fontDir = path & "fonts/";
		if ( directoryExists( path ) ) directoryDelete( path, true );
		directoryCreate( fontDir, true );
		// a file with a font extension that is not a font, and a file that is no font at all
		fileWrite( fontDir & "Broken.ttf", "this is not a TrueType font" );
		fileWrite( fontDir & "readme.txt", "fonts for the test" );

		// route the "pdf" log to a file we can read (only if it is not configured already)
		variables.logFile = path & "pdf.log";
		variables.createdLog = false;
		variables.pw = request.ServerAdminPassword ?: "";
		if ( len( pw ) ) {
			admin action="getLogSettings" type="server" password="#pw#" returnVariable="local.settings";
			variables.createdLog = !listFindNoCase( valueList( settings.name ), "pdf" );
			if ( createdLog ) {
				admin action="updateLogSettings" type="server" password="#pw#"
					name="pdf" level="warn" appenderClass="resource" appenderArgs={ "path": logFile }
					layoutClass="classic" layoutArgs={};
			}
		}
	}

	function afterAll() {
		if ( variables.createdLog ) {
			admin action="removeLogSetting" type="server" password="#variables.pw#" name="pdf";
		}
		if ( directoryExists( variables.path ) ) directoryDelete( variables.path, true );
	}

	function run( testResults, testBox ) {
		describe( "LDEV-7129 cfdocument fontdirectory with a font that can't be loaded", function() {

			it( title="document still renders", body=function( currentSpec ) {
				document type="modern" format="pdf" fontdirectory="#fontDir#" filename="#path#out.pdf" overwrite=true {
					writeOutput( "<p>still renders</p>" );
				}
				pdf action="extractText" source="#path#out.pdf" name="local.text" type="string";
				expect( text ).toInclude( "still renders" );
			});

			it( title="the broken font is logged as a warning, non font files are not", body=function( currentSpec ) {
				// a "pdf" log configured outside this test writes somewhere else
				if ( !variables.createdLog ) return;
				document type="modern" format="pdf" fontdirectory="#fontDir#" filename="#path#out2.pdf" overwrite=true {
					writeOutput( "<p>log</p>" );
				}
				// log appenders can write asynchronously; a sentinel written with writeLog tells whether the
				// configured appender works at all in this environment
				writeLog( text="LDEV7129 sentinel", log="pdf", type="warning" );
				var content = "";
				var waited = 0;
				while ( waited < 10000 ) {
					content = fileExists( logFile ) ? fileRead( logFile ) : "";
					if ( content contains "sentinel" ) break;
					sleep( 250 );
					waited += 250;
				}
				if ( !( content contains "sentinel" ) ) {
					systemOutput( "LDEV7129: the pdf log appender did not write in this environment, log assertions skipped", true );
					return;
				}
				expect( content ).toInclude( "Broken.ttf" );
				expect( content ).toInclude( "failed to load font" );
				expect( content ).notToInclude( "readme.txt" );
			});

		});
	}
}
