component extends="org.lucee.cfml.test.LuceeTestCase" labels="pdf" {

	function run( testResults, testBox ) {
		describe( "LDEV-7132 cfdocument classic engine: page numbers in header and footer", function() {

			it( title="currentpagenumber and totalpagecount are replaced with the page numbers", body=function( currentSpec ) {
				var path = getTempFile( getTempDirectory(), "classic-pagenumbers", "pdf" );
				try {
					cfdocument( format="pdf", type="classic", filename=path, overwrite=true ) {
						cfdocumentitem( type="header" ) {
							writeOutput( "Header #cfdocument.currentpagenumber# of #cfdocument.totalpagecount#" );
						}
						cfdocumentitem( type="footer" ) {
							writeOutput( "Footer #cfdocument.currentpagenumber#/#cfdocument.totalpagecount#" );
						}
						writeOutput( "<p>page one</p>" );
						cfdocumentitem( type="pagebreak" );
						writeOutput( "<p>page two</p>" );
					}
					pdf action="extractText" source=path name="local.text" type="string";
					expect( text ).notToInclude( "${page}" );
					expect( text ).notToInclude( "$[page]" );
					expect( text ).toInclude( "Header 1 of 2" );
					expect( text ).toInclude( "Header 2 of 2" );
					expect( text ).toInclude( "Footer 2/2" );
				}
				finally {
					if ( fileExists( path ) ) fileDelete( path );
				}
			});

		});
	}
}
