component extends="org.lucee.cfml.test.LuceeTestCase" labels="pdf" {
	
	function beforeAll() {
		variables.path = getDirectoryFromPath( getCurrentTemplatePath() ) & "DocumentEmbeddedSvg/generated/";
		if ( directoryExists( variables.path ) ) directoryDelete( variables.path, true );
		if ( !directoryExists( variables.path ) ) directoryCreate( variables.path, true, true );
	}

	function run( testResults, testBox ) {
		describe( "Embedded SVG images in cfdocument", function() {

			it( title="inline base64 and URL-encoded SVG data URI images", body=function( currentSpec ) {
				var variants = [
					{ label: "data:image/svg+xml;base64", color: "red", mode: "wrappedBase64" },
					{ label: "DATA:IMAGE/SVG+XML;charset=utf-8;base64", color: "green", mode: "charsetBase64" },
					{ label: "data:image/svg+xml", color: "blue", mode: "urlEncoded" }
				];
				var pdfFile = path & "base64_svg.pdf";

				document format="pdf" filename="#pdfFile#" overwrite=true {
					writeOutput( '<p>SVG start</p>' );
					for ( var item in variants ) {
						var svg = '<svg xmlns="http://www.w3.org/2000/svg" width="50" height="50"><rect width="50" height="50" fill="#item.color#"/></svg>';
						var src = "";

						if ( item.mode == "wrappedBase64" ) {
							var b64 = toBase64( svg );
							var wrapped = left( b64, 20 ) & chr( 10 ) & mid( b64, 21, len( b64 ) );
							src = "data:image/svg+xml;base64," & wrapped;
						}
						else if ( item.mode == "charsetBase64" ) {
							src = "DATA:IMAGE/SVG+XML;charset=utf-8;base64," & toBase64( svg );
						}
						else {
							src = "data:image/svg+xml," & urlEncodedFormat( svg );
						}

						writeOutput( '<p>#item.label#</p>' );
						writeOutput( '<img src="#src#" width="50" height="50"/>' );
					}
					writeOutput( '<p>SVG end</p>' );
				}

	
				expect( isPDFFile( pdfFile ) ).toBeTrue();
				pdf action="extractText" source="#pdfFile#" name="local.text";
				expect( text ).toInclude( "SVG start" );
				expect( text ).toInclude( "SVG end" );
	
				var stats = variables.inspectPdfGraphics( pdfFile );
				expect( stats.rasterImages >= 3 || stats.vectorOps >= 3 ).toBeTrue(
					"Expected at least 3 raster images or vector Form XObject in PDF, got raster=#stats.rasterImages#, vector=#stats.vectorOps#"
				);
			});

		});
	}

	private struct function inspectPdfGraphics( required string pdfFile ) {
		var rawPdf = charsetEncode( fileReadBinary( arguments.pdfFile ), "ISO-8859-1" );
		var rasterMatches = reMatch( "/Subtype\s*/Image\b", rawPdf );
		var formMatches = reMatch( "/Subtype\s*/Form\b", rawPdf );

		return {
			"vectorOps": arrayLen( formMatches ),
			"rasterImages": arrayLen( rasterMatches )
		};
	}

	function afterAll() {
		var parentDir = getDirectoryFromPath( getCurrentTemplatePath() ) & "DocumentEmbeddedSvg/";
		if ( directoryExists( parentDir ) ) {
			directoryDelete( parentDir, true );
		}
	}
}
