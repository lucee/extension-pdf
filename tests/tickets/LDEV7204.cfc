component extends="org.lucee.cfml.test.LuceeTestCase" labels="pdf" {

	function beforeAll() {
		variables.path = getTempDirectory() & "LDEV7204/";
		if ( directoryExists( variables.path ) ) directoryDelete( variables.path, true );
		directoryCreate( variables.path, true, true );

		var imgPath = replace( variables.path, "\", "/", "all" );
		variables.filePrefix = left( imgPath, 1 ) == "/" ? "file://" : "file:///";
		variables.imgBaseUrl = variables.filePrefix & imgPath;

		var img = imageNew( "", 400, 300, "rgb", "##3a7bd5" );
		imageWrite( img, variables.path & "test.jpg", 0.85, true );
		imageWrite( img, variables.path & "test.webp", 0.85, true );
		fileWrite( variables.path & "broken.webp", "not a valid webp image" );

		// route the "pdf" log to a file we can read (only if it is not configured already)
		variables.logFile = variables.path & "pdf.log";
		variables.pw = request.ServerAdminPassword;
		admin action="getLogSettings" type="server" password="#variables.pw#" returnVariable="local.settings";
		variables.createdLog = !listFindNoCase( valueList( settings.name ), "pdf" );
		if ( variables.createdLog ) {
			admin action="updateLogSettings" type="server" password="#variables.pw#"
				name="pdf" level="warn" appenderClass="resource" appenderArgs={ "path": variables.logFile }
				layoutClass="classic" layoutArgs={};
		}
	}

	function afterAll() {
		if ( variables.createdLog ?: false ) {
			admin action="removeLogSetting" type="server" password="#variables.pw#" name="pdf";
		}
		if ( directoryExists( variables.path ) ) directoryDelete( variables.path, true );
	}

	function run( testResults, testBox ) {
		describe( "LDEV-7204 cfdocument WebP image support and load failure logging", function() {

			it( title="embeds a WebP file image into the generated PDF", body=function( currentSpec ) {
				var pdfFile = variables.path & "test-webp.pdf";
				document format="pdf" filename="#pdfFile#" overwrite=true localurl=true {
					writeOutput( '<html><body><p>webp</p><img src="#variables.imgBaseUrl#test.webp" style="width:200pt;height:150pt"/></body></html>' );
				}

				var extractDir = variables.path & "extracted-webp/";
				directoryCreate( extractDir, true, true );
				pdf action="extractImage" source="#pdfFile#" destination="#extractDir#" imagePrefix="webp" overwrite=true;

				var files = directoryList( extractDir, false, "name" );
				expect( arrayLen( files ) ).toBeGT( 0, "WebP image should be embedded in the PDF" );
				var extracted = imageRead( extractDir & files[ 1 ] );
				expect( imageGetWidth( extracted ) ).toBeGT( 0 );
				expect( imageGetHeight( extracted ) ).toBeGT( 0 );
			});

			it( title="embeds a base64 WebP data URI image into the generated PDF", body=function( currentSpec ) {
				var pdfFile = variables.path & "test-webp-datauri.pdf";
				var b64 = toBase64( fileReadBinary( variables.path & "test.webp" ) );
				document format="pdf" filename="#pdfFile#" overwrite=true {
					writeOutput( '<html><body><p>webp data uri</p><img src="data:image/webp;base64,#b64#" style="width:200pt;height:150pt"/></body></html>' );
				}

				var extractDir = variables.path & "extracted-webp-datauri/";
				directoryCreate( extractDir, true, true );
				pdf action="extractImage" source="#pdfFile#" destination="#extractDir#" imagePrefix="datauri" overwrite=true;

				var files = directoryList( extractDir, false, "name" );
				expect( arrayLen( files ) ).toBeGT( 0, "Base64 WebP data URI image should be embedded in the PDF" );
			});

			it( title="continues to embed JPEG images normally", body=function( currentSpec ) {
				var pdfFile = variables.path & "test-jpg.pdf";
				document format="pdf" filename="#pdfFile#" overwrite=true localurl=true {
					writeOutput( '<html><body><p>jpg</p><img src="#variables.imgBaseUrl#test.jpg" style="width:200pt;height:150pt"/></body></html>' );
				}

				var extractDir = variables.path & "extracted-jpg/";
				directoryCreate( extractDir, true, true );
				pdf action="extractImage" source="#pdfFile#" destination="#extractDir#" imagePrefix="jpg" overwrite=true;

				var files = directoryList( extractDir, false, "name" );
				expect( arrayLen( files ) ).toBeGT( 0, "JPEG image should be embedded in the PDF" );
			});

			it( title="logs a warning with the image URL when an image cannot be loaded and still renders", body=function( currentSpec ) {
				var pdfFile = variables.path & "test-broken.pdf";
				document format="pdf" filename="#pdfFile#" overwrite=true localurl=true {
					writeOutput( '<html><body><p>LDEV-7204 still renders</p><img src="#variables.imgBaseUrl#broken.webp" width="50" height="50"/><img src="#variables.imgBaseUrl#missing-image.webp" width="50" height="50"/></body></html>' );
				}

				pdf action="extractText" source="#pdfFile#" name="local.text" type="string";
				expect( text ).toInclude( "LDEV-7204 still renders" );

				if ( !variables.createdLog ) return;
				writeLog( text="LDEV7204 sentinel", log="pdf", type="warning" );
				var content = "";
				var waited = 0;
				while ( waited < 10000 ) {
					content = fileExists( variables.logFile ) ? fileRead( variables.logFile ) : "";
					if ( content contains "LDEV7204 sentinel" ) break;
					sleep( 250 );
					waited += 250;
				}
				if ( !( content contains "LDEV7204 sentinel" ) ) {
					systemOutput( "LDEV7204: the pdf log appender did not write in this environment, log assertions skipped", true );
					return;
				}
				expect( content ).toInclude( "broken.webp" );
				expect( content ).toInclude( "missing-image.webp" );
				expect( content ).toInclude( "failed to load image" );
			});

		});
	}
}
