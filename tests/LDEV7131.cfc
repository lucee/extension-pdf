component extends="org.lucee.cfml.test.LuceeTestCase" labels="pdf" {

	function beforeAll() {
		variables.path = getTempDirectory() & "LDEV7131/";
		if ( directoryExists( variables.path ) ) directoryDelete( variables.path, true );
		directoryCreate( variables.path );
		fileWrite( path & "page.html", "<html><body><p>from srcfile</p></body></html>" );
	}

	function afterAll() {
		if ( directoryExists( variables.path ) ) directoryDelete( variables.path, true );
	}

	function run( testResults, testBox ) {
		describe( "LDEV-7131 document srcfile without a body", function() {

			it( title="script syntax without body writes the file", body=function( currentSpec ) {
				document format="pdf" srcfile="#path#page.html" filename="#path#script.pdf" overwrite=true;
				expect( fileExists( "#path#script.pdf" ) ).toBeTrue();
				pdf action="extractText" source="#path#script.pdf" name="local.text" type="string";
				expect( text ).toInclude( "from srcfile" );
			});

			it( title="script syntax without body returns the PDF in name", body=function( currentSpec ) {
				document format="pdf" srcfile="#path#page.html" name="local.pdfData";
				expect( isPDFObject( pdfData ) || isBinary( pdfData ) ).toBeTrue();
			});

			it( title="empty body renders the document once", body=function( currentSpec ) {
				document format="pdf" srcfile="#path#page.html" filename="#path#empty.pdf" overwrite=true {}
				pdf action="getInfo" source="#path#empty.pdf" name="local.info";
				expect( info.totalPages ).toBe( 1 );
			});

		});
	}
}
