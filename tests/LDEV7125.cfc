component extends="org.lucee.cfml.test.LuceeTestCase" labels="pdf" {

	function beforeAll() {
		variables.path = getTempDirectory() & "LDEV7125/";
		if ( directoryExists( variables.path ) ) directoryDelete( variables.path, true );
		directoryCreate( variables.path );

		document format="pdf" filename="#path#special.pdf" overwrite=true {
			writeOutput( "<p>Tom &amp; Jerry &lt;tag&gt; it's</p>" );
		}
		document format="pdf" filename="#path#twopages.pdf" overwrite=true {
			writeOutput( "<p>page one</p>" );
			documentItem type="pagebreak";
			writeOutput( "<p>page two</p>" );
		}
	}

	function afterAll() {
		if ( directoryExists( variables.path ) ) directoryDelete( variables.path, true );
	}

	function run( testResults, testBox ) {
		describe( "LDEV-7125 cfpdf action=extractText type=xml", function() {

			it( title="returns well-formed XML when the text contains markup characters", body=function( currentSpec ) {
				pdf action="extractText" source="#path#special.pdf" type="xml" name="local.xmlText";
				expect( isXML( xmlText ) ).toBeTrue( "extractText type=xml must return valid XML: " & xmlText );
				var pageText = xmlParse( xmlText ).DocText.TextPerPage.page[ 1 ].xmlText;
				expect( pageText ).toInclude( "Tom & Jerry <tag>" );
			});

			it( title="has one page element per page with its page number", body=function( currentSpec ) {
				pdf action="extractText" source="#path#twopages.pdf" type="xml" name="local.xmlText";
				var pages = xmlParse( xmlText ).DocText.TextPerPage.page;
				expect( arrayLen( pages ) ).toBe( 2 );
				expect( pages[ 1 ].xmlAttributes.pagenumber ).toBe( 1 );
				expect( pages[ 1 ].xmlText ).toInclude( "page one" );
				expect( pages[ 2 ].xmlAttributes.pagenumber ).toBe( 2 );
				expect( pages[ 2 ].xmlText ).toInclude( "page two" );
			});

			it( title="pages selects a single page", body=function( currentSpec ) {
				pdf action="extractText" source="#path#twopages.pdf" type="string" pages="2" name="local.txt";
				expect( txt ).toInclude( "page two" );
				expect( txt ).notToInclude( "page one" );
			});

		});

		describe( "LDEV-7125 cfpdf extractText and thumbnail close the source PDF", function() {

			it( title="no open file is left behind", body=function( currentSpec ) {
				if ( !directoryExists( "/proc/self/fd" ) ) return;
				var thumbDir = path & "thumbs/";
				directoryCreate( thumbDir );
				// warm up (class loading can open jars)
				pdf action="extractText" source="#path#special.pdf" name="local.t";
				pdf action="thumbnail" source="#path#special.pdf" destination=thumbDir overwrite=true;
				var before = arrayLen( directoryList( "/proc/self/fd" ) );
				loop from=1 to=30 index="local.i" {
					pdf action="extractText" source="#path#special.pdf" name="local.t";
					pdf action="thumbnail" source="#path#special.pdf" destination=thumbDir overwrite=true;
				}
				var after = arrayLen( directoryList( "/proc/self/fd" ) );
				// every PDF left open keeps its file open, 30 iterations x 2 actions would add ~60
				expect( after - before ).toBeLT( 10, "open file descriptors grew from #before# to #after#" );
			});

		});
	}
}
