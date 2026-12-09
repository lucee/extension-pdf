component extends="org.lucee.cfml.test.LuceeTestCase" labels="pdf" {

	function beforeAll() {
		variables.path = getTempDirectory() & "LDEV7123/";
		if ( !directoryExists( variables.path ) ) directoryCreate( variables.path );
	}

	function afterAll() {
		if ( directoryExists( variables.path ) ) directoryDelete( variables.path, true );
	}

	private string function titles( required array bookmarks ) {
		var result = [];
		for ( var bm in arguments.bookmarks ) arrayAppend( result, bm.title );
		return arrayToList( result, "|" );
	}

	function run( testResults, testBox ) {
		describe( "LDEV-7123 cfdocumentitem type=bookmark with the modern engine", function() {

			it( title="bookmark inside a section is added to the outline and not printed", body=function( currentSpec ) {
				var file = variables.path & "sections.pdf";
				document type="modern" format="pdf" bookmark=true filename="#file#" overwrite=true {
					documentsection name="Chapter One" {
						writeOutput( "<h1>Chapter One</h1><p>First chapter.</p>" );
					}
					documentsection name="Chapter Two" {
						writeOutput( "<h1>Chapter Two</h1><p>Second chapter.</p>" );
						documentitem type="bookmark" name="Inner bookmark";
						writeOutput( "<p>After inner bookmark.</p>" );
					}
				}
				pdf action="extractBookmarks" source="#file#" name="local.bm";
				expect( titles( bm ) ).toBe( "Chapter One|Chapter Two|Inner bookmark" );
				expect( bm[ 3 ].pageNumber ).toBe( 2 );
				pdf action="extractText" source="#file#" name="local.text" type="string";
				expect( text ).notToInclude( "Inner bookmark" );
			});

			it( title="bookmark without sections", body=function( currentSpec ) {
				var file = variables.path & "plain.pdf";
				document type="modern" format="pdf" bookmark=true filename="#file#" overwrite=true {
					writeOutput( "<p>page one</p>" );
					documentitem type="pagebreak";
					documentitem type="bookmark" name="Second page";
					writeOutput( "<p>page two</p>" );
				}
				pdf action="extractBookmarks" source="#file#" name="local.bm";
				expect( titles( bm ) ).toBe( "Second page" );
				expect( bm[ 1 ].pageNumber ).toBe( 2 );
			});

			it( title="htmlbookmark headings are kept next to cfdocumentitem bookmarks", body=function( currentSpec ) {
				var file = variables.path & "mixed.pdf";
				document type="modern" format="pdf" bookmark=true htmlbookmark=true filename="#file#" overwrite=true {
					writeOutput( "<h1>Heading One</h1><p>text</p>" );
					documentitem type="bookmark" name="Explicit";
					writeOutput( "<h2>Sub heading</h2><p>text</p><h1>Heading Two</h1>" );
				}
				pdf action="extractBookmarks" source="#file#" name="local.bm";
				expect( titles( bm ) ).toBe( "Heading One|Explicit|Sub heading|Heading Two" );
			});

		});
	}

}
