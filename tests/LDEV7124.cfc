component extends="org.lucee.cfml.test.LuceeTestCase" labels="pdf" {

	function beforeAll() {
		variables.path = getTempDirectory() & "LDEV7124/";
		if ( directoryExists( variables.path ) ) directoryDelete( variables.path, true );
		directoryCreate( variables.path );

		document format="pdf" bookmark=true filename="#path#a.pdf" overwrite=true {
			documentsection name="A1" { writeOutput( "a1" ); }
			documentsection name="A2" { writeOutput( "a2" ); }
		}
		document format="pdf" bookmark=true filename="#path#b.pdf" overwrite=true {
			documentsection name="B1" { writeOutput( "b1" ); }
		}
	}

	function afterAll() {
		if ( directoryExists( variables.path ) ) directoryDelete( variables.path, true );
	}

	private array function titles( required string file ) {
		pdf action="extractBookmarks" source="#arguments.file#" name="local.bm";
		var result = [];
		for ( var b in bm ) arrayAppend( result, b.title );
		return result;
	}

	function run( testResults, testBox ) {
		describe( "LDEV-7124 cfpdf action=merge keepbookmark=true", function() {

			it( title="keeps the bookmarks of all documents without pages", body=function( currentSpec ) {
				expect( arrayToList( titles( path & "a.pdf" ) ) ).toBe( "A1,A2" );
				pdf action="merge" source="#path#a.pdf,#path#b.pdf" destination="#path#merged.pdf" keepbookmark=true overwrite=true;
				expect( arrayToList( titles( path & "merged.pdf" ) ) ).toBe( "A1,A2,B1" );
			});

			it( title="keepbookmark=false still strips the bookmarks", body=function( currentSpec ) {
				pdf action="merge" source="#path#a.pdf,#path#b.pdf" destination="#path#merged-nobm.pdf" keepbookmark=false overwrite=true;
				expect( arrayLen( titles( path & "merged-nobm.pdf" ) ) ).toBe( 0 );
			});

		});
	}
}
