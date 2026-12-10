component extends="org.lucee.cfml.test.LuceeTestCase" labels="pdf" {

	function beforeAll() {
		variables.path = getTempDirectory() & "LDEV7122/";
		if ( !directoryExists( variables.path ) ) directoryCreate( variables.path );
	}

	function afterAll() {
		if ( directoryExists( variables.path ) ) directoryDelete( variables.path, true );
	}

	private struct function firstPageSize( required string file ) {
		// page dictionaries written by cfdocument are not compressed, so the first MediaBox can be read directly
		var raw = toString( fileReadBinary( arguments.file ), "iso-8859-1" );
		var m = reFind( "/MediaBox\s*\[\s*(-?[\d.]+)\s+(-?[\d.]+)\s+(-?[\d.]+)\s+(-?[\d.]+)\s*\]", raw, 1, true );
		expect( m.pos[ 1 ] ).toBeGT( 0, "no MediaBox found" );
		var v = [];
		for ( var i = 2; i <= 5; i++ ) arrayAppend( v, val( mid( raw, m.pos[ i ], m.len[ i ] ) ) );
		return { width: v[ 3 ] - v[ 1 ], height: v[ 4 ] - v[ 2 ] };
	}

	function run( testResults, testBox ) {
		describe( "LDEV-7122 cfdocument modern honours scale", function() {

			it( title="scale keeps the page size", body=function( currentSpec ) {
				var full = variables.path & "full.pdf";
				var half = variables.path & "half.pdf";
				document type="modern" format="pdf" pagetype="A4" filename="#full#" overwrite=true {
					writeOutput( "<p>scaled content</p>" );
				}
				document type="modern" format="pdf" pagetype="A4" scale="50" filename="#half#" overwrite=true {
					writeOutput( "<p>scaled content</p>" );
				}
				pdf action="getInfo" source="#full#" name="local.fullInfo";
				pdf action="getInfo" source="#half#" name="local.halfInfo";
				expect( halfInfo.totalPages ).toBe( 1 );
				var fullSize = firstPageSize( full );
				var halfSize = firstPageSize( half );
				expect( round( halfSize.width ) ).toBe( round( fullSize.width ) );
				expect( round( halfSize.height ) ).toBe( round( fullSize.height ) );
				pdf action="extractText" source="#half#" name="local.text" type="string";
				expect( text ).toInclude( "scaled content" );
			});

			it( title="scale shrinks the content, so it needs fewer pages", body=function( currentSpec ) {
				var full = variables.path & "full-long.pdf";
				var half = variables.path & "half-long.pdf";
				var html = "";
				for ( var i = 1; i <= 200; i++ ) html &= "<p>Line #i#</p>";
				document type="modern" format="pdf" pagetype="A4" filename="#full#" overwrite=true {
					writeOutput( html );
				}
				document type="modern" format="pdf" pagetype="A4" scale="50" filename="#half#" overwrite=true {
					writeOutput( html );
				}
				pdf action="getInfo" source="#full#" name="local.fullInfo";
				pdf action="getInfo" source="#half#" name="local.halfInfo";
				expect( halfInfo.totalPages ).toBeLT( fullInfo.totalPages );
				pdf action="extractText" source="#half#" name="local.text" type="string";
				expect( text ).toInclude( "Line 200" );
			});

		});
	}

}
