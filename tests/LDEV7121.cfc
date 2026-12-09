component extends="org.lucee.cfml.test.LuceeTestCase" labels="pdf" {

	function beforeAll() {
		variables.path = getTempDirectory() & "LDEV7121/";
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
		describe( "LDEV-7121 cfdocument modern: CSS in the document overrides the generated defaults", function() {

			it( title="@page size from the document is used", body=function( currentSpec ) {
				var file = variables.path & "page-size.pdf";
				document type="modern" format="pdf" filename="#file#" overwrite=true {
					writeOutput( "<style>@page { size: A5 landscape; margin: 3cm; }</style><p>A5 landscape</p>" );
				}
				pdf action="getInfo" source="#file#" name="local.info";
				// A5 landscape: 595 x 420 pt (the default page is letter portrait, 612 x 792)
				expect( info.totalPages ).toBe( 1 );
				var size = firstPageSize( file );
				expect( round( size.width ) ).toBe( 595 );
				expect( round( size.height ) ).toBe( 420 );
			});

			it( title="body font-size from the document is used", body=function( currentSpec ) {
				var small = variables.path & "font-small.pdf";
				var dflt = variables.path & "font-default.pdf";
				var text = repeatString( "Lorem ipsum dolor sit amet, consectetur adipiscing elit. ", 400 );
				document type="modern" format="pdf" filename="#small#" overwrite=true {
					writeOutput( "<style>body { font-size: 8pt; }</style><p>#text#</p>" );
				}
				document type="modern" format="pdf" filename="#dflt#" overwrite=true {
					writeOutput( "<p>#text#</p>" );
				}
				pdf action="getInfo" source="#small#" name="local.smallInfo";
				pdf action="getInfo" source="#dflt#" name="local.defaultInfo";
				// 8pt text needs far fewer pages than the generated default of 21px
				expect( smallInfo.totalPages ).toBeLT( defaultInfo.totalPages );
			});

		});
	}

}
