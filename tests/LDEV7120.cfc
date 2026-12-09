component extends="org.lucee.cfml.test.LuceeTestCase" labels="pdf" {

	function beforeAll() {
		variables.path = getTempDirectory() & "LDEV7120/";
		if ( !directoryExists( variables.path ) ) directoryCreate( variables.path );
	}

	function afterAll() {
		if ( directoryExists( variables.path ) ) directoryDelete( variables.path, true );
	}

	function run( testResults, testBox ) {
		describe( "LDEV-7120 cfdocument modern repeats thead/tfoot on every page", function() {

			it( title="thead and tfoot are on every page of a multi page table", body=function( currentSpec ) {
				var file = variables.path & "thead.pdf";
				var html = "<table border='1' cellpadding='5' cellspacing='0' width='100%'>";
				html &= "<thead><tr><th>HEADCELL_A</th><th>HEADCELL_B</th></tr></thead>";
				html &= "<tfoot><tr><td>FOOTCELL_A</td><td>FOOTCELL_B</td></tr></tfoot><tbody>";
				for ( var i = 1; i <= 120; i++ ) {
					html &= "<tr><td>Body #i#</td><td>Value #i#</td></tr>";
				}
				html &= "</tbody></table>";

				document type="modern" format="pdf" pagetype="A4" filename="#file#" overwrite=true {
					writeOutput( html );
				}

				pdf action="getInfo" source="#file#" name="local.info";
				expect( info.totalPages ).toBeGT( 1 );
				for ( var p = 1; p <= info.totalPages; p++ ) {
					pdf action="extractText" source="#file#" pages="#p#" name="local.pageText" type="string";
					expect( pageText ).toInclude( "HEADCELL_A", "thead should repeat on page #p#" );
					expect( pageText ).toInclude( "FOOTCELL_A", "tfoot should repeat on page #p#" );
				}
				pdf action="extractText" source="#file#" name="local.all" type="string";
				for ( var i = 1; i <= 120; i++ ) {
					expect( all ).toInclude( "Body #i#", "row #i# should not be lost" );
				}
			});

		});
	}

}
