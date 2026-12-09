component extends="org.lucee.cfml.test.LuceeTestCase" labels="pdf" {

	function beforeAll() {
		variables.path = getTempDirectory() & "LDEV7126/";
		if ( directoryExists( variables.path ) ) directoryDelete( variables.path, true );
		directoryCreate( variables.path );
		// a PDF with an AcroForm, the text field firstName is filled with "John"
		variables.form = getDirectoryFromPath( getCurrentTemplatePath() ) & "LDEV7126/form-prefilled.pdf";
	}

	function afterAll() {
		if ( directoryExists( variables.path ) ) directoryDelete( variables.path, true );
	}

	// rewrites the file with cfpdf (uncompressed object dictionaries), so the raw bytes can be searched
	private string function rawNormalized( required string file ) {
		var copy = arguments.file & ".copy.pdf";
		pdf action="write" source="#arguments.file#" destination="#copy#" overwrite=true;
		return toString( fileReadBinary( copy ), "iso-8859-1" );
	}

	function run( testResults, testBox ) {
		describe( "LDEV-7126 cfpdf action=write flatten=true", function() {

			it( title="the source has a form field", body=function( currentSpec ) {
				expect( rawNormalized( variables.form ) ).toInclude( "/Widget" );
			});

			it( title="flatten=true removes the form fields, the value stays visible", body=function( currentSpec ) {
				pdf action="write" source="#variables.form#" destination="#path#flat.pdf" flatten=true overwrite=true;
				expect( isPDFFile( "#path#flat.pdf" ) ).toBeTrue();
				// the field value is now page content
				pdf action="extractText" source="#path#flat.pdf" name="local.text" type="string";
				expect( text ).toInclude( "John" );
				var raw = rawNormalized( "#path#flat.pdf" );
				expect( raw ).notToInclude( "/Widget" );
				expect( raw ).notToInclude( "/AcroForm" );
			});

			it( title="without flatten the form fields are kept", body=function( currentSpec ) {
				pdf action="write" source="#variables.form#" destination="#path#kept.pdf" overwrite=true;
				expect( rawNormalized( "#path#kept.pdf" ) ).toInclude( "/Widget" );
			});

			it( title="flatten=true with destination equal to source", body=function( currentSpec ) {
				fileCopy( variables.form, "#path#inplace.pdf" );
				pdf action="write" source="#path#inplace.pdf" destination="#path#inplace.pdf" flatten=true overwrite=true;
				pdf action="extractText" source="#path#inplace.pdf" name="local.text" type="string";
				expect( text ).toInclude( "John" );
				expect( rawNormalized( "#path#inplace.pdf" ) ).notToInclude( "/Widget" );
			});

		});
	}
}
