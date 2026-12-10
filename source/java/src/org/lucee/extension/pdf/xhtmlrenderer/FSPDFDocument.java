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
package org.lucee.extension.pdf.xhtmlrenderer;

import static org.lucee.extension.pdf.PDFDocument.getDomain;

import java.awt.Dimension;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotation;
import org.apache.pdfbox.util.Matrix;
import org.lucee.extension.pdf.PDFDocument;
import org.lucee.extension.pdf.PDFPageMark;
import org.lucee.extension.pdf.util.ClassUtil;
import org.lucee.extension.pdf.util.Margin;
import org.lucee.extension.pdf.util.XMLUtil;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xhtmlrenderer.pdf.ITextFontResolver;
import org.xhtmlrenderer.pdf.ITextOutputDevice;
import org.xhtmlrenderer.pdf.ITextRenderer;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

import com.lowagie.text.DocumentException;
import com.lowagie.text.pdf.BaseFont;

import lucee.commons.io.log.Log;
import lucee.commons.io.res.ContentType;
import lucee.commons.net.http.HTTPResponse;
import lucee.loader.engine.CFMLEngineFactory;
import lucee.loader.util.Util;
import lucee.runtime.PageContext;
import lucee.runtime.config.ConfigWeb;
import lucee.runtime.exp.PageException;
import lucee.runtime.net.proxy.ProxyData;
import lucee.runtime.util.Strings;

public final class FSPDFDocument extends PDFDocument {

	public FSPDFDocument() {}

	@Override
	public byte[] _render(Dimension dimension, double unitFactor, PageContext pc, boolean generategenerateOutlines) throws PageException, IOException, DocumentException {
		// user agent with connect/read timeouts for stylesheets and images Flying Saucer loads itself
		ITextOutputDevice outputDevice = new ITextOutputDevice(ITextRenderer.DEFAULT_DOTS_PER_POINT);
		TimeoutUserAgent fsUserAgent = new TimeoutUserAgent(outputDevice, getRemoteTimeoutMillis());
		ITextRenderer renderer = new ITextRenderer(ITextRenderer.DEFAULT_DOTS_PER_POINT, ITextRenderer.DEFAULT_DOTS_PER_PIXEL, outputDevice, fsUserAgent);

		// prepare(fontDirectory, "fs.properties");

		// fonts
		ITextFontResolver resolver = renderer.getFontResolver();
		File[] children = fontDirectory.listFiles();
		for (File child: children) {
			try {
				resolver.addFont(child.getAbsolutePath(), BaseFont.IDENTITY_H, fontembed);
			}
			catch (Exception e) {
				logFontError(pc, child, e);
			}
		}

		// resolver.addFontDirectory(fontDirectory.getCanonicalPath(), fontembed);

		// margin
		double mt = margintop;
		if (mt <= 0D) mt = getHeader() != null ? MARGIN_WITH_HF : MARGIN_INIT;
		double mb = marginbottom;
		if (mb <= 0D) mb = getFooter() != null ? MARGIN_WITH_HF : MARGIN_INIT;

		Margin margin = new Margin(this, unitFactor, margintop, marginbottom, marginleft, marginright);

		// scale: render on a page enlarged by 100/scale, then scale every page back down to the requested
		// size, so the content (not the page) ends up smaller
		boolean scaled = scale > 0 && scale < 100;
		if (scaled) {
			double factor = 100D / scale;
			dimension = new Dimension((int) Math.round(dimension.getWidth() * factor), (int) Math.round(dimension.getHeight() * factor));
			margin.setScaleFactor(factor);
		}

		if ((margin.getLeftAsPoint() + margin.getRightAsPoint()) > dimension.getWidth()) throw engine.getExceptionUtil().createApplicationException(
				"current document width (" + engine.getCastUtil().toString(dimension.getWidth()) + " point) is smaller that specified horizontal margin  ("
						+ engine.getCastUtil().toString(margin.getLeftAsPoint() + margin.getRightAsPoint()) + " point).",
				"1 in = " + Math.round(1 * UNIT_FACTOR_IN) + " point and 1 cm = " + Math.round(1 * UNIT_FACTOR_CM) + " point");
		if ((margin.getTopAsPoint() + margin.getBottomAsPoint()) > dimension.getHeight()) throw engine.getExceptionUtil().createApplicationException(
				"current document height (" + engine.getCastUtil().toString(dimension.getHeight()) + " point) is smaller that specified vertical margin  ("
						+ engine.getCastUtil().toString(margin.getTopAsPoint() + margin.getBottomAsPoint()) + " point).",
				"1 in = " + Math.round(1 * UNIT_FACTOR_IN) + " point and 1 cm = " + Math.round(1 * UNIT_FACTOR_CM) + " point");

		// Size
		// TODO pd4ml.setPageInsets(new Insets(mTop,mLeft,mBottom,mRight));
		// TODO pd4ml.setPageSize(dimension);

		// content
		ByteArrayOutputStream baos = new ByteArrayOutputStream();
		try {
			content(renderer, pc, baos, margin, dimension, getPageOffset());

		}
		catch (Exception e) {
			throw engine.getCastUtil().toPageException(e);
		}
		finally {
			engine.getIOUtil().closeSilent(baos);
		}
		if (scaled) return scalePages(baos.toByteArray(), scale / 100F);
		return baos.toByteArray();
	}

	/**
	 * Scales the content of every page by the given factor and shrinks the page to match, link
	 * annotations are moved along so they stay on top of their content.
	 */
	private static byte[] scalePages(byte[] pdf, float factor) throws IOException {
		PDDocument doc = Loader.loadPDF(pdf);
		try {
			Matrix matrix = Matrix.getScaleInstance(factor, factor);
			for (PDPage page: doc.getPages()) {
				PDRectangle box = page.getMediaBox();
				try (PDPageContentStream cs = new PDPageContentStream(doc, page, PDPageContentStream.AppendMode.PREPEND, false)) {
					cs.transform(matrix);
				}
				PDRectangle scaledBox = new PDRectangle(box.getLowerLeftX() * factor, box.getLowerLeftY() * factor, box.getWidth() * factor, box.getHeight() * factor);
				page.setMediaBox(scaledBox);
				page.setCropBox(scaledBox);
				for (PDAnnotation annot: page.getAnnotations()) {
					PDRectangle r = annot.getRectangle();
					if (r != null) annot.setRectangle(new PDRectangle(r.getLowerLeftX() * factor, r.getLowerLeftY() * factor, r.getWidth() * factor, r.getHeight() * factor));
				}
			}
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			doc.save(out);
			return out.toByteArray();
		}
		finally {
			doc.close();
		}
	}

	private void content(ITextRenderer renderer, PageContext pc, OutputStream os, Margin margin, Dimension dimension, int pageOffset)
			throws PageException, IOException, SAXException, DocumentException {
		ConfigWeb config = pc.getConfig();
		// body
		Document doc;
		if (!Util.isEmpty(body, true)) {
			doc = parseHTML(XMLUtil.toInputSource(body), margin, dimension, pageOffset, true);
			URL base = getBase(pc);
			toLocalSource(engine, pc, doc.getDocumentElement(), base.getHost() + ":" + base.getPort());
			createPDF(pc, renderer, doc, os, base);
		}
		// srcfile
		else if (srcfile != null) {
			if (charset == null) charset = pc.getResourceCharset();

			// mimetype
			if (mimeType == MIMETYPE_OTHER) {
				setMimetype(CFMLEngineFactory.getInstance().getResourceUtil().getContentType(srcfile));
			}
			InputStream is = srcfile.getInputStream();
			try {

				URL base = new URL("file://" + srcfile);
				if (!localUrl) {
					String abs = srcfile.getAbsolutePath();
					String contract = ClassUtil.ContractPath(pc, abs);
					if (!abs.equals(contract)) {
						base = engine.getHTTPUtil().toURL(getDomain(pc) + contract);
					}
				}

				// URL base = localUrl?new URL("file://"+srcfile):getBase();
				render(pc, renderer, is, os, base, margin, dimension, pageOffset);
			}
			catch (Throwable t) {
				if (t instanceof ThreadDeath) throw (ThreadDeath) t;
			}
			finally {
				Util.closeEL(is);
			}
		}
		// src
		else if (src != null) {
			if (charset == null) charset = pc.getResourceCharset();
			URL url = engine.getHTTPUtil().toURL(src);

			// set Proxy
			if (Util.isEmpty(proxyserver) && config.isProxyEnableFor(url.getHost())) {
				ProxyData pd = config.getProxyData();
				proxyserver = pd == null ? null : pd.getServer();
				proxyport = pd == null ? 0 : pd.getPort();
				proxyuser = pd == null ? null : pd.getUsername();
				proxypassword = pd == null ? null : pd.getPassword();
			}
			HTTPResponse method = engine.getHTTPUtil().get(url, authUser, authPassword, getRemoteTimeoutMillis(), null, userAgent, proxyserver, proxyport, proxyuser, proxypassword, null);

			// mimetype
			if (mimeType == MIMETYPE_OTHER) {
				ContentType ct = method.getContentType();
				if (ct != null) setMimetype(ct);
			}

			InputStream is = new ByteArrayInputStream(method.getContentAsByteArray());
			try {
				render(pc, renderer, is, os, url, margin, dimension, pageOffset);
			}
			finally {
				engine.getIOUtil().closeSilent(is);
			}
		}
		else {
			createPDF(renderer, "<html><body> </body></html>", os);
		}
	}

	private void render(PageContext pc, ITextRenderer renderer, InputStream is, OutputStream os, URL base, Margin margin, Dimension dim, int pageOffset)
			throws PageException, IOException, SAXException, DocumentException {
		try {
			// text/html
			if (mimeType == MIMETYPE_TEXT_HTML || mimeType == MIMETYPE_OTHER) {
				InputSource input = new InputSource(engine.getIOUtil().getReader(is, charset));
				Document doc = parseHTML(input, margin, dim, pageOffset, true);
				createPDF(pc, renderer, doc, os, base);
			}
			// text
			else if (mimeType == MIMETYPE_TEXT) {
				body = engine.getIOUtil().toString(is, charset);
				body = "<html><body><pre>" + engine.getHTMLUtil().escapeHTML(body) + "</pre></body></html>";
				createPDF(renderer, body, os);
			}
			// image
			else if (mimeType == MIMETYPE_IMAGE) {
				File tmpDir = CFMLEngineFactory.getTempDirectory();
				File tmp = new File(tmpDir, this + "-" + Math.random());
				engine.getIOUtil().copy(is, new FileOutputStream(tmp), true, true);
				body = "<html><body><img src=\"file://" + tmp + "\"></body></html>"; // TODO test this
				try {
					createPDF(renderer, body, os);
				}
				finally {
					tmp.delete();
				}
			}
			// Application
			else if (mimeType == MIMETYPE_APPLICATION_PDF) {
				engine.getIOUtil().copy(is, os, true, true);
			}
			else {
				throw engine.getExceptionUtil().createApplicationException("this mime type is not supported!");
			}
		}
		finally {
			Util.closeEL(is, os);
		}
	}

	private void createPDF(PageContext pc, ITextRenderer renderer, Document doc, OutputStream os, URL base) throws DocumentException, MalformedURLException {
		if (base == null) base = searchBaseURL(doc);
		if (base == null) base = getRequestURL(pc);
		renderer.setDocument(doc, base == null ? null : base.toExternalForm());
		renderer.layout();
		renderer.createPDF(os);
	}

	private void createPDF(ITextRenderer renderer, String xhtml, OutputStream os) throws DocumentException {
		renderer.setDocumentFromString(xhtml);
		renderer.layout();
		renderer.createPDF(os);
	}

	@Override
	public void pageBreak(PageContext pc) throws IOException {
		pc.forceWrite("<p class=\"pagebreak\"/>");
	}

	private static final String BOOKMARK_ID_PREFIX = "luceefsbm";

	// cfdocumentitem type="bookmark" in this document: {name, anchor id}
	private final List<String[]> explicitBookmarks = new ArrayList<String[]>();

	@Override
	public void bookmark(PageContext pc, String name) throws IOException {
		String id = BOOKMARK_ID_PREFIX + explicitBookmarks.size();
		explicitBookmarks.add(new String[] { name, id });
		pc.forceWrite("<a id=\"" + id + "\"></a>");
	}

	@Override
	public boolean hasExplicitBookmarks() {
		return !explicitBookmarks.isEmpty();
	}

	/**
	 * Flying Saucer creates the outline from the &lt;bookmarks&gt; element in the head. Without it, it
	 * falls back to the html headings, so when the document has cfdocumentitem bookmarks the headings
	 * (with htmlbookmark=true) are added as well, in document order and nested by heading level, the
	 * cfdocumentitem bookmarks below the heading they follow.
	 */
	private void addBookmarks(Document doc, Element head, Element body) {
		if (explicitBookmarks.isEmpty()) return;
		Map<String, String> names = new HashMap<String, String>();
		for (String[] bm: explicitBookmarks) {
			names.put(bm[1], bm[0]);
		}

		Element root = doc.createElement("bookmarks");
		// stack of open bookmark elements and their level (1-6 headings, 7 for cfdocumentitem)
		List<Element> parents = new ArrayList<Element>();
		List<Integer> levels = new ArrayList<Integer>();
		boolean headings = getHtmlBookmark();
		int headingIndex = 0;

		List<Element> elements = new ArrayList<Element>();
		collect(body, elements, headings);
		for (Element el: elements) {
			String name, href;
			int level;
			String tag = el.getNodeName().toLowerCase();
			if ("a".equals(tag)) {
				href = el.getAttribute("id");
				name = names.get(href);
				level = 7;
			}
			else {
				name = el.getTextContent() == null ? "" : el.getTextContent().trim();
				if (name.isEmpty()) continue;
				href = el.getAttribute("id");
				if (Util.isEmpty(href)) {
					href = BOOKMARK_ID_PREFIX + "h" + (headingIndex++);
					el.setAttribute("id", href);
				}
				level = tag.charAt(1) - '0';
			}
			while (!levels.isEmpty() && levels.get(levels.size() - 1) >= level) {
				levels.remove(levels.size() - 1);
				parents.remove(parents.size() - 1);
			}
			Element bm = doc.createElement("bookmark");
			bm.setAttribute("name", name);
			bm.setAttribute("href", "#" + href);
			(parents.isEmpty() ? root : parents.get(parents.size() - 1)).appendChild(bm);
			parents.add(bm);
			levels.add(level);
		}
		head.appendChild(root);
	}

	private void collect(Node node, List<Element> elements, boolean headings) {
		NodeList children = node.getChildNodes();
		int len = children.getLength();
		for (int i = 0; i < len; i++) {
			Node n = children.item(i);
			if (!(n instanceof Element)) continue;
			Element el = (Element) n;
			String tag = el.getNodeName().toLowerCase();
			if ("a".equals(tag) && el.getAttribute("id").startsWith(BOOKMARK_ID_PREFIX)) elements.add(el);
			else if (headings && tag.length() == 2 && tag.charAt(0) == 'h' && tag.charAt(1) >= '1' && tag.charAt(1) <= '6') elements.add(el);
			collect(el, elements, headings);
		}
	}

	private Document parseHTML(InputSource is, Margin margin, Dimension dimension, int pageOffset, boolean addHF) throws IOException, SAXException, PageException {
		Document doc = XMLUtil.parseHTML(is);

		Element head = tag(doc, "head");
		Element body = tag(doc, "body");

		// no body
		if (body == null) {
			body = doc.createElement("body");
			doc.getDocumentElement().appendChild(body);
		}
		// no head
		if (head == null) {
			head = doc.createElement("head");
			doc.getDocumentElement().insertBefore(head, body);
		}

		PDFPageMark h = getHeader();
		PDFPageMark f = getFooter();

		// we have header or body
		if (addHF) {
			if (h != null || f != null) {
				if (h != null) add(doc, body, "luceefsheader");

				if (f != null) add(doc, body, "luceefsfooter");

				String raw = XMLUtil.toString(doc, false, true, null, null, null);
				Strings util = CFMLEngineFactory.getInstance().getStringUtil();
				if (h != null) raw = util.replace(raw, "{{{luceefsheader}}}", h.getHtmlTemplate(), true, false);
				if (f != null) raw = util.replace(raw, "{{{luceefsfooter}}}", f.getHtmlTemplate(), true, false);
				return parseHTML(XMLUtil.toInputSource(raw), margin, dimension, pageOffset, false);
			}
		}

		// body
		// add css for page break, header and footer
		StringBuilder sb = new StringBuilder();
		sb.append("@media print {").append('\n');
		sb.append(".pagebreak { page-break-after:always }").append('\n');
		if (h != null) sb.append("div.luceefsheader {display: block; position: running(header);}").append('\n');
		if (f != null) sb.append("div.luceefsfooter {display: block; position: running(footer);}").append('\n');
		sb.append("}").append('\n');

		if (h != null) sb.append("@page { @top-center    { content: element(header) }}").append('\n');
		if (f != null) sb.append("@page { @bottom-center { content: element(footer) }}").append('\n');

		// repeat <thead>/<tfoot> on every page a table spans (Flying Saucer only does that with paginate)
		sb.append("table { -fs-table-paginate: paginate; }").append('\n');
		sb.append(".luceefspagenumber:before {content: counter(page);}").append('\n');
		sb.append(".luceefspagecount:before {content: counter(pages);}").append('\n');
		sb.append(".luceefssecpagenumber:before {content: counter(page);}").append('\n');
		sb.append(".luceefssecpagecount:before {content: counter(pages);}").append('\n');

		sb.append("@page { margin: " + margin.getTop() + " " + margin.getRight() + " " + margin.getBottom() + " " + margin.getLeft() + "}").append('\n');
		sb.append("@page { size: " + asString(dimension.getWidth()) + " " + asString(dimension.getHeight()) + ";}").append('\n');
		sb.append("body {font-size: 21px;}").append('\n');

		// the defaults derived from the tag attributes go first, so CSS in the document (e.g. @page size
		// or margin, body font-size) comes later in the cascade and wins
		Element style = doc.createElement("style");
		style.appendChild(doc.createTextNode(sb.toString()));
		head.insertBefore(style, head.getFirstChild());

		moveStyleScript(head, body);
		addBookmarks(doc, head, body);
		return doc;
	}

	private String asString(double d) throws PageException {
		return engine.getCastUtil().toString(d) + "pt";
	}

	private void add(Document doc, Element body, String name) throws SAXException, IOException {
		Element div = doc.createElement("div");
		div.setAttribute("class", name);
		div.appendChild(doc.createTextNode("{{{" + name + "}}}"));
		Node first = body.getFirstChild();
		if (first != null) body.insertBefore(div, first);
		else body.appendChild(div);

	}

	private static void moveStyleScript(Element head, Node p) {
		NodeList nl = p.getChildNodes();
		Node n;
		Element e;
		int len = nl.getLength();
		for (int i = 0; i < len; i++) {
			n = nl.item(i);
			// we only care about tags
			if (n instanceof Element) {
				e = (Element) n;
				if ("style".equalsIgnoreCase(e.getNodeName()) || "script".equalsIgnoreCase(e.getNodeName())) {
					// move to header
					p.removeChild(e);
					head.appendChild(e);
				}
				else moveStyleScript(head, e);
			}
		}
	}

	private Element tag(Document doc, String name) {
		Element root = doc.getDocumentElement();
		NodeList nl = root.getChildNodes();
		Node n;
		int len = nl.getLength();
		for (int i = 0; i < len; i++) {
			n = nl.item(i);
			if (n instanceof Element && name.equalsIgnoreCase(n.getNodeName())) {
				return (Element) n;
			}
		}
		return null;
	}

	private static final String[] FONT_EXTENSIONS = { ".ttf", ".otf", ".ttc", ".afm", ".pfm", ".pfb" };

	/**
	 * a font in fontdirectory that can't be loaded used to be ignored silently, and the document then
	 * rendered with a fallback font; log it so the cause can be found. Files that are not fonts at all
	 * (readme, .DS_Store, ...) are only logged at debug level.
	 */
	private static void logFontError(PageContext pc, File file, Exception e) {
		Log log = getPdfLog(pc);
		if (log == null) return;
		String name = file.getName().toLowerCase();
		boolean isFont = false;
		for (String ext: FONT_EXTENSIONS) {
			if (name.endsWith(ext)) {
				isFont = true;
				break;
			}
		}
		if (isFont) log.log(Log.LEVEL_WARN, "pdf", "cfdocument fontdirectory: failed to load font [" + file.getAbsolutePath() + "], it is ignored", e);
		else log.log(Log.LEVEL_DEBUG, "pdf", "cfdocument fontdirectory: ignoring [" + file.getAbsolutePath() + "], not a loadable font: " + e.getMessage());
	}

	private static Log getPdfLog(PageContext pc) {
		if (pc == null) return null;
		Log log = pc.getConfig().getLog("pdf");
		if (log == null) log = pc.getConfig().getLog("application");
		return log;
	}

	@Override
	public String handlePageNumbers(String html) {
		html = Util.replace(html.trim(), "{currentsectionpagenumber}", "<span class=\"luceefssecpagenumber\"/>", false);
		html = Util.replace(html, "{totalsectionpagecount}", "<span class=\"luceefssecpagecount\"/>", false);

		html = Util.replace(html, "{currentpagenumber}", "<span class=\"luceefspagenumber\"/>", false);
		html = Util.replace(html, "{totalpagecount}", "<span class=\"luceefspagecount\"/>", false);
		return html;
	}
}