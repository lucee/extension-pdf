component extends="org.lucee.cfml.test.LuceeTestCase" labels="pdf" {

	function beforeAll() {
		variables.License = createObject( "java", "org.lucee.extension.pdf.pd4ml.lib.Pd4mlLicense", "org.lucee.pdf.extension" );
		variables.base = getTempDirectory() & "ldev7118-" & createUniqueID() & "/";
		variables.serverDir = variables.base & "server/";
		variables.webDir = variables.base & "web/";
		directoryCreate( variables.serverDir, true );
		directoryCreate( variables.webDir, true );
		// dummy values, these are not valid PD4ML licenses
		variables.dummy = {
			prop: "DUMMY-PROP-" & createUniqueID(),
			env: "DUMMY-ENV-" & createUniqueID(),
			server: "DUMMY-SERVER-" & createUniqueID(),
			web: "DUMMY-WEB-" & createUniqueID()
		};
	}

	function afterAll() {
		if ( directoryExists( variables.base ) ) directoryDelete( variables.base, true );
	}


	private function dir( required string path ) {
		return createObject( "java", "java.io.File" ).init( arguments.path );
	}

	private function resolve( prop="", env="", server="", web="" ) {
		return variables.License.resolve(
			len( arguments.prop ) ? arguments.prop : javacast( "null", "" ),
			len( arguments.env ) ? arguments.env : javacast( "null", "" ),
			len( arguments.server ) ? dir( arguments.server ) : javacast( "null", "" ),
			len( arguments.web ) ? dir( arguments.web ) : javacast( "null", "" ) );
	}

	function run( testResults, testBox ) {

		describe( "LDEV-7118 PD4ML license sources", function() {

			beforeEach( function() {
				// clean state, no license files
				loop array=[ serverDir, webDir ] item="local.d" {
					if ( fileExists( d & "pd4ml.lic" ) ) fileDelete( d & "pd4ml.lic" );
				}
			} );

			it( title="nothing configured", body=function( currentSpec ) {
				var r = resolve( server=serverDir, web=webDir );
				expect( r.isConfigured() ).toBeFalse();
			} );

			it( title="empty values are the same as not set", body=function( currentSpec ) {
				var r = variables.License.resolve( "   ", "", javacast( "null", "" ), javacast( "null", "" ) );
				expect( r.isConfigured() ).toBeFalse();
			} );

			it( title="system property wins over everything else", body=function( currentSpec ) {
				fileWrite( serverDir & "pd4ml.lic", dummy.server );
				fileWrite( webDir & "pd4ml.lic", dummy.web );
				var r = resolve( prop=dummy.prop, env=dummy.env, server=serverDir, web=webDir );
				expect( r.getSource() ).toBe( "system property lucee.pdf.pd4ml.license" );
				expect( r.getValue() ).toBe( dummy.prop );
			} );

			it( title="environment variable wins over the files", body=function( currentSpec ) {
				fileWrite( serverDir & "pd4ml.lic", dummy.server );
				fileWrite( webDir & "pd4ml.lic", dummy.web );
				var r = resolve( env=dummy.env, server=serverDir, web=webDir );
				expect( r.getSource() ).toBe( "environment variable LUCEE_PDF_PD4ML_LICENSE" );
				expect( r.getValue() ).toBe( dummy.env );
			} );

			it( title="server context file wins over the web context file", body=function( currentSpec ) {
				fileWrite( serverDir & "pd4ml.lic", dummy.server & chr( 10 ) );
				fileWrite( webDir & "pd4ml.lic", dummy.web );
				var r = resolve( server=serverDir, web=webDir );
				expect( r.getSource() ).toBe( "pd4ml.lic in the server context directory" );
				expect( r.getValue() ).toBe( dummy.server );
			} );

			it( title="web context file is used if nothing else is set", body=function( currentSpec ) {
				fileWrite( webDir & "pd4ml.lic", dummy.web );
				var r = resolve( server=serverDir, web=webDir );
				expect( r.getSource() ).toBe( "pd4ml.lic in the web context directory" );
				expect( r.getValue() ).toBe( dummy.web );
			} );

			it( title="value can be a path to a license file", body=function( currentSpec ) {
				var f = base & "my-license.lic";
				fileWrite( f, dummy.prop & chr( 10 ) );
				var r = resolve( prop=f );
				expect( r.isUnreadable() ).toBeFalse();
				expect( r.getValue() ).toBe( dummy.prop );
			} );

			it( title="value can be a file URL", body=function( currentSpec ) {
				var f = base & "my-url-license.lic";
				fileWrite( f, dummy.env );
				var r = resolve( env="file:" & f );
				expect( r.isUnreadable() ).toBeFalse();
				expect( r.getValue() ).toBe( dummy.env );
			} );

			it( title="a configured but unreadable source is reported and does not fall through", body=function( currentSpec ) {
				fileWrite( serverDir & "pd4ml.lic", dummy.server );
				var r = resolve( prop=base & "does-not-exist.lic", server=serverDir );
				expect( r.isConfigured() ).toBeTrue();
				expect( r.isUnreadable() ).toBeTrue();
				expect( r.getSource() ).toBe( "system property lucee.pdf.pd4ml.license" );
				expect( isNull( r.getValue() ) ).toBeTrue();
			} );

			it( title="an empty license file is reported as unreadable", body=function( currentSpec ) {
				fileWrite( serverDir & "pd4ml.lic", "  " );
				var r = resolve( server=serverDir );
				expect( r.isConfigured() ).toBeTrue();
				expect( r.isUnreadable() ).toBeTrue();
			} );

			it( title="the license value never shows up in toString", body=function( currentSpec ) {
				var r = resolve( prop=dummy.prop );
				expect( r.toString() ).notToInclude( dummy.prop );
				expect( r.toString() ).toInclude( "lucee.pdf.pd4ml.license" );
			} );

		} );

		describe( "LDEV-7118 classic engine without a usable license", function() {

			it( title="classic engine still renders a PDF", body=function( currentSpec ) {
				// a license is either not configured or (as a dummy) rejected by PD4ML, in both cases rendering must work
				document format="pdf" type="classic" name="local.pdf" {
					writeOutput( "<html><body><p>LDEV-7118 classic engine</p></body></html>" );
				}
				expect( isBinary( pdf ) ).toBeTrue();
				expect( left( toString( pdf, "iso-8859-1" ), 4 ) ).toBe( "%PDF" );
			} );

			it( title="modern engine is unaffected", body=function( currentSpec ) {
				document format="pdf" type="modern" name="local.pdf" {
					writeOutput( "<html><body><p>LDEV-7118 modern engine</p></body></html>" );
				}
				expect( isBinary( pdf ) ).toBeTrue();
				expect( left( toString( pdf, "iso-8859-1" ), 4 ) ).toBe( "%PDF" );
			} );

		} );
	}

}
