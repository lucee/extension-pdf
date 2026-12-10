component extends="org.lucee.cfml.test.LuceeTestCase" labels="pdf" {

	function beforeAll() {
		variables.uri = contractPath( getDirectoryFromPath( getCurrentTemplatePath() ) ) & "/LDEV7136/render.cfm";
		variables.path = getTempDirectory() & "LDEV7136/";
		if ( !directoryExists( variables.path ) ) directoryCreate( variables.path );
	}

	function afterAll() {
		if ( directoryExists( variables.path ) ) directoryDelete( variables.path, true );
	}

	function run( testResults, testBox ) {
		describe( "LDEV-7136 encrypted cfdocument streamed to the response", function() {
			for ( var type in [ "classic", "modern" ] ) {
				it( title="Content-Length matches the encrypted bytes [type=#type#]", data={ type: type }, body=function( data ) {
					var res = _internalRequest( template: variables.uri, urls: { type: data.type } );
					expect( res ).toHaveKey( "filecontent_binary" );
					var bytes = res.filecontent_binary;
					expect( res.headers ).toHaveKey( "content-length" );
					expect( len( bytes ) ).toBe( val( res.headers[ "content-length" ] ) );

					// the streamed bytes must be a complete pdf that opens with the password
					var file = variables.path & data.type & ".pdf";
					fileWrite( file, bytes );
					pdf action="extractText" source="#file#" password="secret" name="local.text" type="string";
					expect( text ).toInclude( "LDEV-7136" );
					expect( function() {
						pdf action="extractText" source="#file#" name="local.text" type="string";
					}).toThrow(); // encrypted, no password
				});
			}
		});
	}
}
