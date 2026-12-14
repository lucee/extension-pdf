/**
 *
 * Copyright (c) 2015, Lucee Assosication Switzerland
 *
 * This library is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 2.1 of the License, or (at your option) any later version.
 *
 * This library is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with this library.  If not, see <http://www.gnu.org/licenses/>.
 *
 **/
package org.lucee.extension.pdf;

import java.awt.Dimension;
import java.awt.Font;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.util.Matrix;

import org.lucee.extension.pdf.util.Margin;
import org.lucee.extension.pdf.util.XMLUtil;
import org.lucee.extension.pdf.xhtmlrenderer.FSPDFDocument;
import org.w3c.dom.Attr;
import org.w3c.dom.CharacterData;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import lucee.commons.io.res.ContentType;
import lucee.commons.io.res.Resource;
import lucee.commons.net.http.HTTPResponse;
import lucee.loader.engine.CFMLEngine;
import lucee.loader.engine.CFMLEngineFactory;
import lucee.loader.util.Util;
import lucee.runtime.Component;
import lucee.runtime.PageContext;
import lucee.runtime.exp.PageException;
import lucee.runtime.type.Struct;
import lucee.runtime.type.UDF;
import lucee.runtime.util.ResourceUtil;

public abstract class PDFDocument {

	// PageType
	public static final Dimension PAGETYPE_ISOB5 = new Dimension(501, 709);
	public static final Dimension PAGETYPE_ISOB4 = new Dimension(709, 1002);
	public static final Dimension PAGETYPE_ISOB3 = new Dimension(1002, 1418);
	public static final Dimension PAGETYPE_ISOB2 = new Dimension(1418, 2004);
	public static final Dimension PAGETYPE_ISOB1 = new Dimension(2004, 2836);
	public static final Dimension PAGETYPE_ISOB0 = new Dimension(2836, 4008);
	public static final Dimension PAGETYPE_HALFLETTER = new Dimension(396, 612);
	public static final Dimension PAGETYPE_LETTER = new Dimension(612, 792);
	public static final Dimension PAGETYPE_TABLOID = new Dimension(792, 1224);
	public static final Dimension PAGETYPE_LEDGER = new Dimension(1224, 792);
	public static final Dimension PAGETYPE_NOTE = new Dimension(540, 720);
	public static final Dimension PAGETYPE_LEGAL = new Dimension(612, 1008);

	public static final Dimension PAGETYPE_A10 = new Dimension(74, 105);
	public static final Dimension PAGETYPE_A9 = new Dimension(105, 148);
	public static final Dimension PAGETYPE_A8 = new Dimension(148, 210);
	public static final Dimension PAGETYPE_A7 = new Dimension(210, 297);
	public static final Dimension PAGETYPE_A6 = new Dimension(297, 421);
	public static final Dimension PAGETYPE_A5 = new Dimension(421, 595);
	public static final Dimension PAGETYPE_A4 = new Dimension(595, 842);
	public static final Dimension PAGETYPE_A3 = new Dimension(842, 1190);
	public static final Dimension PAGETYPE_A2 = new Dimension(1190, 1684);
	public static final Dimension PAGETYPE_A1 = new Dimension(1684, 2384);
	public static final Dimension PAGETYPE_A0 = new Dimension(2384, 3370);

	public static final Dimension PAGETYPE_B4 = new Dimension(708, 1000);
	public static final Dimension PAGETYPE_B5 = new Dimension(499, 708);
	public static final Dimension PAGETYPE_B4_JIS = new Dimension(728, 1031);
	public static final Dimension PAGETYPE_B5_JIS = new Dimension(516, 728);
	public static final Dimension PAGETYPE_CUSTOM = new Dimension(1, 1);

	// orientation
	public static final int ORIENTATION_UNDEFINED = 0;
	public static final int ORIENTATION_LANDSCAPE = 1;
	public static final int ORIENTATION_PORTRAIT = 2;

	// encryption
	public static final int ENC_NONE = 0;
	public static final int ENC_40BIT = 1;
	public static final int ENC_128BIT = 2;

	// remote fetches
	/**
	 * default connect and read timeout for every remote (http/https) fetch while rendering a document:
	 * the src document, images and stylesheets. Can be changed with the system property
	 * lucee.pdf.remote.timeout or the environment variable LUCEE_PDF_REMOTE_TIMEOUT (milliseconds).
	 */
	public static final int DEFAULT_REMOTE_TIMEOUT_MILLIS = 30000;
	public static final String REMOTE_TIMEOUT_PROPERTY = "lucee.pdf.remote.timeout";
	public static final String REMOTE_TIMEOUT_ENV = "LUCEE_PDF_REMOTE_TIMEOUT";

	// fontembed
	public static final int FONT_EMBED_NO = 0;
	public static final int FONT_EMBED_YES = 1;
	public static final int FONT_EMBED_SELECTIVE = FONT_EMBED_YES;

	// unit
	public static final double UNIT_FACTOR_CM = Margin.UNIT_FACTOR_CM;// 85d / 3d;// =28.333333333333333333333333333333333333333333;
	public static final double UNIT_FACTOR_IN = Margin.UNIT_FACTOR_IN;// UNIT_FACTOR_CM * 2.54;
	public static final double UNIT_FACTOR_POINT = Margin.UNIT_FACTOR_PT;// 1;
	public static final double UNIT_FACTOR_PIXEL = Margin.UNIT_FACTOR_PX;// 1d/12d/16d;

	// margin init
	public static final int MARGIN_INIT = 36;
	public static final int MARGIN_WITH_HF = 73;

	// mimetype
	protected static final int MIMETYPE_TEXT_HTML = 0;
	protected static final int MIMETYPE_TEXT = 1;
	protected static final int MIMETYPE_IMAGE = 2;
	protected static final int MIMETYPE_APPLICATION = 3;
	protected static final int MIMETYPE_APPLICATION_PDF = 4;
	protected static final int MIMETYPE_OTHER = -1;

	protected double margintop = -1;
	protected double marginbottom = -1;
	protected double marginleft = -1;
	protected double marginright = -1;

	protected int mimeType = MIMETYPE_OTHER;
	protected Charset charset = null;

	// No default value applied here, because a PDFDocument may represent either
	// a cfdocument or a cfdocumentsection. We only want the former to have a
	// default, so we will set it in Document instead, because Document is aware
	// of the context.
	protected int orientation = ORIENTATION_UNDEFINED;

	protected boolean backgroundvisible;
	protected boolean fontembed = true;
	protected PDFPageMark header;
	protected PDFPageMark footer;

	protected String proxyserver;
	protected int proxyport = 80;
	protected String proxyuser = null;
	protected String proxypassword = "";

	protected String src = null;
	protected Resource srcfile = null;
	protected String body;
	// private boolean isEvaluation;
	protected String name;
	protected String authUser;
	protected String authPassword;
	protected String userAgent;
	protected boolean localUrl;
	protected boolean bookmark;
	protected boolean htmlBookmark;
	protected final CFMLEngine engine;
	protected Object onResourceFetch;
	protected int scale = -1;
	protected Resource debugHtml;
	protected File fontDirectory;
	private int pageOffset;
	private int startPageNumber;
	private int firstPageNumber = 1;
	private int initialPageNumber;
	private int pages;
	private List<Resource> tempFiles = new ArrayList<>();
	private final List<String[]> htmlBookmarks = new ArrayList<>();
	private final List<String[]> headingBookmarks = new ArrayList<>();
	// explicit and heading bookmarks in document order: {name, anchor id, "explicit" or "heading"}
	private final List<String[]> outlineOrder = new ArrayList<>();

	public static final int TYPE_NONE = 0;
	public static final int TYPE_FS = 1; // AKA "modern"
	protected static final String ON_RESOURCE_FETCH = "onResourceFetch";
	private static long id = 0;

	public PDFDocument() {
		engine = CFMLEngineFactory.getInstance();
		userAgent = "Lucee PDF Extension";

	}

	public static PDFDocument newInstance(int type) throws PageException {
		switch (type) {
			case TYPE_FS:
			case TYPE_NONE:
				return new FSPDFDocument();
			default:
				throw CFMLEngineFactory.getInstance().getExceptionUtil().createApplicationException("unsupported PDF engine type [" + type + "]");
		}
	}

	public static void validateEngine(String engine) throws PageException {
		if (engine == null) return;
		String str = engine.trim().toLowerCase();
		if ("classic".equals(str) || "pd4ml".equals(str)) {
			throw CFMLEngineFactory.getInstance().getExceptionUtil()
					.createApplicationException("PDF engine [" + engine + "] is no longer supported, please use [modern] instead.");
		}
	}

	public final void setHeader(PDFPageMark header) {
		this.header = header;
	}

	public final void setFooter(PDFPageMark footer) {
		this.footer = footer;
	}

	/**
	 * @param marginbottom the marginbottom to set
	 */
	public final void setMarginbottom(double marginbottom) {
		this.marginbottom = marginbottom;
	}

	/**
	 * @param marginleft the marginleft to set
	 */
	public final void setMarginleft(double marginleft) {
		this.marginleft = marginleft;
	}

	/**
	 * @param marginright the marginright to set
	 */
	public final void setMarginright(double marginright) {
		this.marginright = marginright;
	}

	/**
	 * @param margintop the margintop to set
	 */
	public final void setMargintop(double margintop) {
		this.margintop = margintop;
	}

	/**
	 * @param ct the mimetype to set
	 * @throws PageException
	 */
	public final void setMimetype(ContentType ct) throws PageException {
		// mimetype
		if (ct.getMimeType().startsWith("text/html")) mimeType = MIMETYPE_TEXT_HTML;
		else if (ct.getMimeType().startsWith("text/")) mimeType = MIMETYPE_TEXT;
		else if (ct.getMimeType().startsWith("image/")) mimeType = MIMETYPE_IMAGE;
		else if (ct.getMimeType().startsWith("application/pdf")) mimeType = MIMETYPE_APPLICATION_PDF;
		else mimeType = MIMETYPE_OTHER;

		// charset
		String strCharset = ct.getCharset();
		if (!Util.isEmpty(strCharset, true)) {
			charset = engine.getCastUtil().toCharset(strCharset);
		}
	}

	public final void setMimetype(String strMimetype) throws PageException {
		strMimetype = strMimetype.toLowerCase().trim();

		// mimetype
		if (strMimetype.startsWith("text/html")) mimeType = MIMETYPE_TEXT_HTML;
		else if (strMimetype.startsWith("text/")) mimeType = MIMETYPE_TEXT;
		else if (strMimetype.startsWith("image/")) mimeType = MIMETYPE_IMAGE;
		else if (strMimetype.startsWith("application/pdf")) mimeType = MIMETYPE_APPLICATION_PDF;
		else mimeType = MIMETYPE_OTHER;

		// charset
		String[] arr = engine.getListUtil().toStringArray(strMimetype, ";");
		if (arr.length >= 2) {
			strMimetype = arr[0].trim();
			for (int i = 1; i < arr.length; i++) {
				String[] item = engine.getListUtil().toStringArray(arr[i], "=");
				if (item.length == 1) {
					charset = engine.getCastUtil().toCharset(item[0].trim());
					break;
				}
				else if (item.length == 2 && item[0].trim().equals("charset")) {
					charset = engine.getCastUtil().toCharset(item[1].trim());
					break;
				}
			}
		}
	}

	public int getOrientation() {
		return this.orientation;
	}

	/**
	 * @param orientation the orientation to set
	 * @throws PageException
	 */
	public void setOrientation(String strOrientation) throws PageException {
		if (Util.isEmpty(strOrientation, true)) return;
		strOrientation = strOrientation.trim();
		if ("portrait".equalsIgnoreCase(strOrientation)) setOrientation(ORIENTATION_PORTRAIT);
		else if ("landscape".equalsIgnoreCase(strOrientation)) setOrientation(ORIENTATION_LANDSCAPE);
		else throw engine.getExceptionUtil().createApplicationException("Invalid orientation [" + strOrientation + "], valid orientations are [portrait, landscape]");
	}

	/**
	 * Set the orientation, without any parameter checking. Use this when the calling method cannot
	 * throw exceptions, and be careful!
	 * 
	 * @param orientation the orientation to set. ("portrait" or "landscape")
	 */
	public void setOrientation(int orientation) {
		this.orientation = orientation;
	}

	/**
	 * set the value proxyserver Host name or IP address of a proxy server.
	 *
	 * @param proxyserver value to set
	 **/
	public final void setProxyserver(String proxyserver) {
		this.proxyserver = proxyserver;
	}

	/**
	 * set the value proxyport The port number on the proxy server from which the object is requested.
	 * Default is 80. When used with resolveURL, the URLs of retrieved documents that specify a port
	 * number are automatically resolved to preserve links in the retrieved document.
	 *
	 * @param proxyport value to set
	 **/
	public final void setProxyport(int proxyport) {
		this.proxyport = proxyport;
	}

	/**
	 * set the value username When required by a proxy server, a valid username.
	 *
	 * @param proxyuser value to set
	 **/
	public final void setProxyuser(String proxyuser) {
		this.proxyuser = proxyuser;
	}

	/**
	 * set the value password When required by a proxy server, a valid password.
	 *
	 * @param proxypassword value to set
	 **/
	public final void setProxypassword(String proxypassword) {
		this.proxypassword = proxypassword;
	}

	/**
	 * @param src
	 * @throws PageException
	 */
	public final void setSrc(String src) throws PageException {
		if (srcfile != null) throw engine.getExceptionUtil().createApplicationException("You cannot specify both the [src] and [srcfile] attributes");
		this.src = src;
	}

	/**
	 * @param srcfile the srcfile to set
	 * @throws PageException
	 */
	public final void setSrcfile(Resource srcfile) throws PageException {
		if (src != null) throw engine.getExceptionUtil().createApplicationException("You cannot specify both the [src] and [srcfile] attributes");
		this.srcfile = srcfile;
	}

	public final void setBody(String body) {
		this.body = body;
	}

	public final String getBody() {
		return body;
	}

	public abstract byte[] _render(Dimension dimension, double unitFactor, PageContext pc, boolean generategenerateOutlines) throws Exception;

	public final byte[] render(Dimension dimension, double unitFactor, PageContext pc, boolean generategenerateOutlines) throws Exception {
		try {
			byte[] pdf = _render(dimension, unitFactor, pc, generategenerateOutlines);
			if (scale > 0 && scale < 100) {
				pdf = scalePages(pdf, scale / 100.0);
			}
			return pdf;
		}
		finally {
			clean();
		}
	}

	protected byte[] scalePages(byte[] pdfBytes, double scaleFactor) throws IOException {
		try (PDDocument doc = Loader.loadPDF(new RandomAccessReadBuffer(pdfBytes))) {
			for (PDPage page : doc.getPages()) {
				PDRectangle original = page.getMediaBox();
				float newWidth = (float) (original.getWidth() * scaleFactor);
				float newHeight = (float) (original.getHeight() * scaleFactor);

				try (PDPageContentStream cs = new PDPageContentStream(doc, page, PDPageContentStream.AppendMode.PREPEND, false)) {
					cs.transform(Matrix.getScaleInstance((float) scaleFactor, (float) scaleFactor));
				}

				page.setMediaBox(new PDRectangle(newWidth, newHeight));
				page.setCropBox(new PDRectangle(newWidth, newHeight));
			}
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			doc.save(out);
			return out.toByteArray();
		}
	}

	private void clean() {
		for (Resource tmp: tempFiles) {
			if (!tmp.delete() && tmp instanceof File) {
				((File) tmp).deleteOnExit();
			}

		}
		tempFiles.iterator();
	}

	public final PDFPageMark getHeader() {
		return header;
	}

	public final PDFPageMark getFooter() {
		return footer;
	}

	public final void setFontembed(int fontembed) {
		this.fontembed = fontembed != FONT_EMBED_NO;
	}

	public final void setFontDirectory(File fontdirectory) {
		this.fontDirectory = fontdirectory;
	}

	/**
	 * @return the name
	 */
	public final String getName() {
		return name;
	}

	/**
	 * @param name the name to set
	 */
	public final void setName(String name) {
		this.name = name;
	}

	/**
	 * @return the authUser
	 */
	public final String getAuthUser() {
		return authUser;
	}

	/**
	 * @param authUser the authUser to set
	 */
	public final void setAuthUser(String authUser) {
		this.authUser = authUser;
	}

	/**
	 * @return the authPassword
	 */
	public final String getAuthPassword() {
		return authPassword;
	}

	/**
	 * @param authPassword the authPassword to set
	 */
	public final void setAuthPassword(String authPassword) {
		this.authPassword = authPassword;
	}

	/**
	 * @return the userAgent
	 */
	public final String getUserAgent() {
		return userAgent;
	}

	/**
	 * @param userAgent the userAgent to set
	 */
	public final void setUserAgent(String userAgent) {
		this.userAgent = userAgent;
	}

	/**
	 * @return the proxyserver
	 */
	public final String getProxyserver() {
		return proxyserver;
	}

	/**
	 * @return the proxyport
	 */
	public final int getProxyport() {
		return proxyport;
	}

	/**
	 * @return the proxyuser
	 */
	public final String getProxyuser() {
		return proxyuser;
	}

	/**
	 * @return the proxypassword
	 */
	public final String getProxypassword() {
		return proxypassword;
	}

	public final boolean hasProxy() {
		return !Util.isEmpty(proxyserver);
	}

	/**
	 * @return the localUrl
	 */
	public final boolean getLocalUrl() {
		return localUrl;
	}

	/**
	 * @param localUrl the localUrl to set
	 */
	public final void setLocalUrl(boolean localUrl) {
		this.localUrl = localUrl;
	}

	/**
	 * @return the bookmark
	 */
	public final boolean getBookmark() {
		return bookmark;
	}

	/**
	 * @param bookmark the bookmark to set
	 */
	public final void setBookmark(boolean bookmark) {
		this.bookmark = bookmark;
	}

	/**
	 * @return the htmlBookmark
	 */
	public final boolean getHtmlBookmark() {
		return htmlBookmark;
	}

	/**
	 * @param htmlBookmark the htmlBookmark to set
	 */
	public final void setHtmlBookmark(boolean htmlBookmark) {
		this.htmlBookmark = htmlBookmark;
	}

	public final void setDebugHtml(Resource debugHtml) {
		this.debugHtml = debugHtml;
	}

	public final Resource getDebugHtml() {
		return debugHtml;
	}

	public final void setOnResourceFetch(Object onResourceFetch) {
		this.onResourceFetch = onResourceFetch;
	}

	public final boolean hasResourceHandler() {
		return onResourceFetch != null;
	}

	/**
	 * Asks the resourceHandler (a UDF/closure, or a component with an onResourceFetch method) for the
	 * content of the given URL.
	 *
	 * @return the content, or null when no handler is set or the handler returned null (the caller
	 *         then fetches the resource as usual)
	 */
	public final byte[] fetchFromResourceHandler(PageContext pc, String url) throws PageException {
		if (onResourceFetch == null) return null;
		Struct args = engine.getCreationUtil().createStruct();
		args.setEL("url", url);
		args.setEL("parsedUrl", toParsedUrl(url));

		Object result = null;
		if (onResourceFetch instanceof Component) {
			Component cfc = (Component) onResourceFetch;
			if (cfc.get(engine.getCreationUtil().createKey(ON_RESOURCE_FETCH), null) instanceof UDF) {
				result = cfc.callWithNamedValues(pc, ON_RESOURCE_FETCH, args);
			}
		}
		else if (onResourceFetch instanceof UDF) {
			result = ((UDF) onResourceFetch).callWithNamedValues(pc, args, true);
		}
		else {
			throw engine.getExceptionUtil().createApplicationException(
					"attribute [resourceHandler] must be a function or a component with a function [" + ON_RESOURCE_FETCH + "]");
		}

		if (result == null) return null;
		if (result instanceof byte[]) return (byte[]) result;
		return engine.getCastUtil().toString(result).getBytes(StandardCharsets.UTF_8);
	}

	private Struct toParsedUrl(String url) {
		Struct parsed = engine.getCreationUtil().createStruct();
		try {
			URL u = new URL(url);
			parsed.setEL("protocol", u.getProtocol());
			parsed.setEL("host", u.getHost());
			parsed.setEL("port", Integer.valueOf(u.getPort() == -1 ? u.getDefaultPort() : u.getPort()));
			parsed.setEL("path", u.getPath());
			parsed.setEL("query", u.getQuery() != null ? u.getQuery() : "");
			parsed.setEL("fragment", u.getRef() != null ? u.getRef() : "");
		}
		catch (MalformedURLException e) {
			parsed.setEL("protocol", "");
			parsed.setEL("host", "");
			parsed.setEL("port", Integer.valueOf(-1));
			parsed.setEL("path", url);
			parsed.setEL("query", "");
			parsed.setEL("fragment", "");
		}
		return parsed;
	}

	public final void setScale(int scale) {
		this.scale = scale;
	}

	public final int getScale() {
		return scale;
	}

	public double getMargintop() {
		return margintop;
	}

	public double getMarginbottom() {
		return marginbottom;
	}

	public double getMarginleft() {
		return marginleft;
	}

	public double getMarginright() {
		return marginright;
	}

	public File getFontDirectory() {
		return fontDirectory;
	}

	public boolean getFontembed() {
		return fontembed;
	}

	protected final static URL getRequestURL(PageContext pc) {
		if (pc == null) return null;
		try {
			Object req = getHttpServletRequest(pc);
			return CFMLEngineFactory.getInstance().getHTTPUtil().toURL(getDirectoryFromPath(getRequestURL(req, false)));
		}
		catch (Throwable t) {
			if (t instanceof ThreadDeath) throw (ThreadDeath) t;
			return null;
		}
	}

	private final static String getRequestURL(Object req, boolean includeQueryString) {
		try {
			Class<?> reqClass = req.getClass();
			StringBuffer sb = (StringBuffer) reqClass.getMethod("getRequestURL").invoke(req);
			int maxpos = sb.indexOf("/", 8);
			if (maxpos > -1) {
				boolean isSecure = (boolean) reqClass.getMethod("isSecure").invoke(req);
				if (isSecure) {
					if (sb.substring(maxpos - 4, maxpos).equals(":443")) sb.delete(maxpos - 4, maxpos);
				}
				else {
					if (sb.substring(maxpos - 3, maxpos).equals(":80")) sb.delete(maxpos - 3, maxpos);
				}
				if (includeQueryString) {
					String qs = (String) reqClass.getMethod("getQueryString").invoke(req);
					if (!Util.isEmpty(qs)) sb.append('?').append(qs);
				}
			}
			return sb.toString();
		}
		catch (Exception e) {
			return "";
		}
	}

	public static String getDomain(PageContext pc) {
		try {
			Object req = getHttpServletRequest(pc);
			Class<?> reqClass = req.getClass();
			boolean isSecure = (boolean) reqClass.getMethod("isSecure").invoke(req);
			String serverName = (String) reqClass.getMethod("getServerName").invoke(req);
			int serverPort = (int) reqClass.getMethod("getServerPort").invoke(req);
			String contextPath = (String) reqClass.getMethod("getContextPath").invoke(req);
			StringBuilder sb = new StringBuilder();
			sb.append(isSecure ? "https://" : "http://");
			sb.append(serverName);
			sb.append(':');
			sb.append(serverPort);
			if (!Util.isEmpty(contextPath)) sb.append(contextPath);
			return sb.toString();
		}
		catch (Exception e) {
			return "";
		}
	}

	protected static URL getBase(PageContext pc) throws MalformedURLException, PageException, RuntimeException {
		if (pc == null) return null;
		try {
			Object req = getHttpServletRequest(pc);
			String userAgent = (String) req.getClass().getMethod("getHeader", String.class).invoke(req, "User-Agent");
			if (!Util.isEmpty(userAgent) && userAgent.startsWith("Java")) return null;
			String url = getRequestURL(req, false);
			return CFMLEngineFactory.getInstance().getHTTPUtil().toURL(url, -1, true);
		}
		catch (ReflectiveOperationException e) {
			return null;
		}
	}

	public static Object getHttpServletRequest(PageContext pc) {
		try {
			return pc.getClass().getMethod("getHttpServletRequest").invoke(pc);
		}
		catch (ReflectiveOperationException e) {
			throw new RuntimeException("failed to get HttpServletRequest from PageContext", e);
		}
	}

	public static Object getHttpServletResponse(PageContext pc) {
		try {
			return pc.getClass().getMethod("getHttpServletResponse").invoke(pc);
		}
		catch (ReflectiveOperationException e) {
			throw new RuntimeException("failed to get HttpServletResponse from PageContext", e);
		}
	}

	public final static String getDirectoryFromPath(String path) {
		int posOfLastDel = path.lastIndexOf('/');
		String parent = "";

		if (path.lastIndexOf('\\') > posOfLastDel) posOfLastDel = path.lastIndexOf("\\");
		if (posOfLastDel != -1) parent = path.substring(0, posOfLastDel + 1);
		else if (path.equals(".") || path.equals("..")) parent = String.valueOf(File.separatorChar);
		else if (path.startsWith(".")) parent = String.valueOf(File.separatorChar);
		else parent = String.valueOf(File.separatorChar);
		return parent;
	}

	protected static URL searchBaseURL(Document doc) {
		Element html = doc.getDocumentElement();
		NodeList list = html.getChildNodes();
		Node n;
		for (int i = list.getLength() - 1; i >= 0; i--) {
			n = list.item(i);
			// head
			if (n instanceof Element && n.getNodeName().equalsIgnoreCase("head")) {
				Element head = (Element) n;
				NodeList _list = html.getChildNodes();
				for (int _i = _list.getLength() - 1; _i >= 0; _i--) {
					n = list.item(i);
					// base
					if (n instanceof Element && n.getNodeName().equalsIgnoreCase("base")) {
						Element base = (Element) n;
						String href = base.getAttribute("href");
						if (!Util.isEmpty(href)) {
							try {
								return CFMLEngineFactory.getInstance().getHTTPUtil().toURL(href);
							}
							catch (MalformedURLException e) {}
						}
					}

				}
			}
		}
		return null;
	}

	public static String toHTML(Node node) throws PageException {
		if (Node.DOCUMENT_NODE == node.getNodeType()) return toHTML(XMLUtil.getRootElement(node));

		StringBuilder sb = new StringBuilder();
		toHTML(node, sb);
		return sb.toString();
	}

	private static void toHTML(Node node, StringBuilder sb) throws PageException {
		short type = node.getNodeType();
		if (Node.ELEMENT_NODE == type) {
			Element el = (Element) node;
			String tagName = el.getTagName();
			sb.append('<');
			sb.append(tagName);

			NamedNodeMap attrs = el.getAttributes();
			Attr attr;
			int len = attrs.getLength();
			for (int i = 0; i < len; i++) {
				attr = (Attr) attrs.item(i);
				sb.append(' ');
				sb.append(attr.getName());
				sb.append("=\"");
				sb.append(attr.getValue());
				sb.append('"');
			}
			NodeList children = el.getChildNodes();
			len = children.getLength();

			boolean doEndTag = len != 0 || (tagName.length() == 4 && (tagName.equalsIgnoreCase("head") || tagName.equalsIgnoreCase("body")));

			if (!doEndTag) sb.append(" />");
			else sb.append('>');

			for (int i = 0; i < len; i++) {
				toHTML(children.item(i), sb);
			}

			if (doEndTag) {
				sb.append("</");
				sb.append(el.getTagName());
				sb.append('>');
			}
		}
		else if (node instanceof CharacterData) {
			sb.append(CFMLEngineFactory.getInstance().getHTMLUtil().escapeHTML(node.getNodeValue()));
		}
	}

	protected void prepare(File fontDirectory, String propertyName) {
		if (!fontDirectory.isDirectory()) return;
		File fontProps = new File(fontDirectory, propertyName);
		if (fontProps.isFile()) return;

		// create file content
		StringBuilder sb = new StringBuilder("# generated by the Lucee PDF Extension based on the files in this directory");
		sb.append("\n");
		File[] children = fontDirectory.listFiles();
		String name;
		for (File child: children) {
			if (!child.getName().toLowerCase().endsWith(".ttf")) continue;
			try {
				name = Font.createFont(Font.TRUETYPE_FONT, child).getName();
				sb.append(engine.getStringUtil().replace(name, " ", "\\ ", false, false)).append('=').append(child.getName()).append('\n');
			}
			catch (Exception e) {
				e.printStackTrace();
			}
		}

		// create the file
		try {
			engine.getIOUtil().copy(new ByteArrayInputStream(sb.toString().trim().getBytes("UTF-8")), new FileOutputStream(fontProps), true, true);
		}
		catch (Exception e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
	}

	public final static int toPoint(double value, double unitFactor) {
		if (value < 0) return MARGIN_INIT;
		return (int) Math.round(value * unitFactor);
		// return r;
	}

	public abstract void pageBreak(PageContext pc) throws IOException;

	public void htmlBookmark(PageContext pc, String name) throws IOException {
		String id = "luceebm" + htmlBookmarks.size();
		htmlBookmarks.add(new String[] { name, id });
		pc.forceWrite("<a id=\"" + id + "\"></a>");
	}

	protected final List<String[]> getHtmlBookmarks() {
		return htmlBookmarks;
	}

	public final boolean hasExplicitBookmarks() {
		return !htmlBookmarks.isEmpty();
	}

	public final List<String[]> getExplicitBookmarks() {
		return htmlBookmarks;
	}

	protected final void clearHeadingBookmarks() {
		headingBookmarks.clear();
		outlineOrder.clear();
	}

	protected final void addOutlineEntry(String name, String id, boolean explicit) {
		outlineOrder.add(new String[] { name, id, explicit ? "explicit" : "heading" });
	}

	/**
	 * @return the explicit (cfdocumentitem) and heading bookmarks in the order they appear in the
	 *         document, empty when the document has no heading bookmarks or no explicit bookmarks
	 */
	public final List<String[]> getOutlineOrder() {
		return outlineOrder;
	}

	protected final void addHeadingBookmark(String name, String id) {
		headingBookmarks.add(new String[] { name, id });
	}

	public final List<String[]> getHeadingBookmarks() {
		return headingBookmarks;
	}

	public final Resource getSrcfile() {
		return srcfile;
	}

	public final String getSrc() {
		return src;
	}

	public abstract String handlePageNumbers(String html);

	/**
	 * the startPageNumber attribute of cfdocumentsection, 0 if not set
	 */
	public void setStartPageNumber(int startPageNumber) {
		this.startPageNumber = startPageNumber;
	}

	public int getStartPageNumber() {
		return startPageNumber;
	}

	/**
	 * number of the first page of this document (section), set before rendering
	 */
	public void setFirstPageNumber(int firstPageNumber) {
		this.firstPageNumber = firstPageNumber;
	}

	public int getFirstPageNumber() {
		return firstPageNumber;
	}

	/**
	 * first page number handed to the renderer, 0 keeps the default numbering
	 */
	public void setInitialPageNumber(int initialPageNumber) {
		this.initialPageNumber = initialPageNumber;
	}

	public int getInitialPageNumber() {
		return initialPageNumber;
	}

	public void setPageOffset(int pageOffset) {
		this.pageOffset = pageOffset;
	}

	public int getPageOffset() {
		return pageOffset;
	}

	public void setPages(int pages) {
		this.pages = pages;
	}

	public int getPages() {
		return pages;
	}

	public void setHFIndex(int i) {
		if (header != null) header.setIndex(i);
		if (footer != null) footer.setIndex(i);
	}

	/**
	 * @return the connect/read timeout in milliseconds for remote fetches, see
	 *         {@link #DEFAULT_REMOTE_TIMEOUT_MILLIS}
	 */
	public static int getRemoteTimeoutMillis() {
		String v = System.getProperty(REMOTE_TIMEOUT_PROPERTY);
		if (Util.isEmpty(v, true)) v = System.getenv(REMOTE_TIMEOUT_ENV);
		if (!Util.isEmpty(v, true)) {
			try {
				int t = Integer.parseInt(v.trim());
				if (t > 0) return t;
			}
			catch (NumberFormatException nfe) {
				// use the default
			}
		}
		return DEFAULT_REMOTE_TIMEOUT_MILLIS;
	}

	protected void toLocalSource(CFMLEngine engine, PageContext pc, Node n, String hostPort) {
		if (n.getNodeName().equalsIgnoreCase("img") && n instanceof Element) {
			Element e = (Element) n;
			String src = e.getAttribute("src");
			try {
				if (hasResourceHandler() && isRemoteUrl(engine, src)) {
					// leave it to the renderer's user agent, which asks the resourceHandler first
				}
				else if (isRemoteUrl(engine, src)) {
					// fetched with a timeout; the http resource used below has none and can hang the request
					e.setAttribute("src", toLocalSource(engine, engine.getHTTPUtil().toURL(src.trim())));
				}
				else if (!engine.getStringUtil().startsWithIgnoreCase(src.trim(), "data:image")) {
					Resource res = engine.getCastUtil().toResource(src, null);
					if (res != null) e.setAttribute("src", toLocalSource(engine, res));
				}
				else if (engine.getStringUtil().startsWithIgnoreCase(src.trim(), "data:image/svg+xml")) {
					String trimmed = src.trim();
					int commaIdx = trimmed.indexOf(',');
					if (commaIdx > 0) {
						String header = trimmed.substring(0, commaIdx).toLowerCase();
						// Zagotovi, da je MIME tip res image/svg+xml (in ne npr. image/svg+xml-nekaj)
						if (header.equals("data:image/svg+xml") || header.startsWith("data:image/svg+xml;")) {
							String payload = trimmed.substring(commaIdx + 1);
							byte[] svgBytes;

							if (header.endsWith(";base64")) {
								// MimeDecoder ignores line breaks and whitespace inside the base64 payload
								svgBytes = java.util.Base64.getMimeDecoder().decode(payload);
							}
							else {
								// Ohrani dobesedne znake '+' v URL-kodiranih SVG-jih
								String decoded = java.net.URLDecoder.decode(payload.replace("+", "%2B"), java.nio.charset.StandardCharsets.UTF_8.name());
								svgBytes = decoded.getBytes(java.nio.charset.StandardCharsets.UTF_8);
							}

							Resource tmp = engine.getResourceUtil().getTempDirectory().getRealResource(uid() + ".svg");
							engine.getIOUtil().copy(new java.io.ByteArrayInputStream(svgBytes), tmp, true);
							tempFiles.add(tmp);

							e.setAttribute("src", ((File) tmp).toURI().toURL().toString());
						}
					}
				}
				else e.setAttribute("src", cleanBase64Image(src));
			}
			catch (Exception mue) {}
		}
		else {
			NodeList children = n.getChildNodes();
			int len = children.getLength();
			for (int i = 0; i < len; i++) {
				toLocalSource(engine, pc, children.item(i), hostPort);
			}
		}
	}

	private static boolean isRemoteUrl(CFMLEngine engine, String src) {
		if (src == null) return false;
		String s = src.trim();
		return engine.getStringUtil().startsWithIgnoreCase(s, "http://") || engine.getStringUtil().startsWithIgnoreCase(s, "https://");
	}

	private static String cleanBase64Image(String src) {
		return src.trim().replaceAll(";base64,\\s+", ";base64,");
	}

	protected String toLocalSource(CFMLEngine engine, URL url) {
		try {
			String name = url.getFile();
			String expType = null;
			if (engine.getStringUtil().endsWithIgnoreCase(name, ".jpg")) expType = "image/jpeg";
			else if (engine.getStringUtil().endsWithIgnoreCase(name, ".png")) expType = "image/png";
			else if (engine.getStringUtil().endsWithIgnoreCase(name, ".gif")) expType = "image/gif";

			if (expType != null) {
				HTTPResponse rsp = engine.getHTTPUtil().get(url, null, null, getRemoteTimeoutMillis(), null, null, null, -1, null, null, null);
				if (expType.equals(rsp.getContentType().toString())) {
					String b64 = engine.getCastUtil().toBase64(rsp.getContentAsByteArray());
					return "data:" + expType + ";base64," + b64;
				}
			}
		}
		catch (Exception e) {}
		return url.toExternalForm();
	}

	protected String toLocalSource(CFMLEngine engine, Resource res) {
		// local URL Path
		try {
			if (!(res instanceof File)) {
				ResourceUtil util = engine.getResourceUtil();
				String ext = util.getExtension(res, "tmp");
				Resource tmp = util.getTempDirectory().getRealResource(uid() + "." + ext);
				engine.getIOUtil().copy(res, tmp);
				res = tmp;
				tempFiles.add(tmp);
			}
			return ((File) res).toURI().toURL().toString();
		}
		catch (Exception e) {}

		// local base 64
		try {
			String name = res.getName();
			String expType = null;
			if (engine.getStringUtil().endsWithIgnoreCase(name, ".jpg")) expType = "image/jpeg";
			else if (engine.getStringUtil().endsWithIgnoreCase(name, ".png")) expType = "image/png";
			else if (engine.getStringUtil().endsWithIgnoreCase(name, ".gif")) expType = "image/gif";

			if (expType != null) {
				ContentType ct = engine.getResourceUtil().getContentType(res);
				if (expType.equals(ct.getMimeType())) {
					ByteArrayOutputStream baos = new ByteArrayOutputStream();
					engine.getIOUtil().copy(res.getInputStream(), baos, true, true);
					String b64 = engine.getCastUtil().toBase64(baos.toByteArray());
					return "data:" + expType + ";base64," + b64;
				}
			}
		}
		catch (Exception e) {}

		// simply cleaned path
		try {
			return res.getCanonicalPath();
		}
		catch (Exception e) {
			return res.getAbsolutePath();
		}
	}

	private synchronized static String uid() {
		if (id < 0) id = 0;
		return Long.toString(++id, Character.MAX_RADIX);
	}

}
