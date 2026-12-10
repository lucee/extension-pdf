/**
 *
 * Copyright (c) 2014, the Railo Company Ltd. All rights reserved.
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
package org.lucee.extension.pdf.util;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.imageio.ImageIO;

import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPageTree;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.pdmodel.graphics.PDXObject;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.lucee.extension.pdf.PDFDocument;
import org.lucee.extension.pdf.PDFStruct;
import org.lucee.extension.pdf.tag.Constants;

import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.pdf.PRAcroForm;
import org.openpdf.text.pdf.PdfCopy;
import org.openpdf.text.pdf.PdfImportedPage;
import org.openpdf.text.pdf.PdfArray;
import org.openpdf.text.pdf.PdfObject;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.PdfString;
import org.openpdf.text.pdf.PdfWriter;
import org.openpdf.text.pdf.SimpleBookmark;
import org.openpdf.text.pdf.SimpleNamedDestination;
import org.openpdf.text.pdf.PRIndirectReference;

import lucee.commons.io.res.Resource;
import lucee.loader.engine.CFMLEngine;
import lucee.loader.engine.CFMLEngineFactory;
import lucee.loader.util.Util;
import lucee.runtime.PageContext;
import lucee.runtime.exp.PageException;
import lucee.runtime.type.Array;
import lucee.runtime.type.Struct;
import lucee.runtime.util.ListUtil;

public class PDFUtil {

	public static final int ENCRYPT_RC4_40 = PdfWriter.STANDARD_ENCRYPTION_40;
	public static final int ENCRYPT_RC4_128 = PdfWriter.STANDARD_ENCRYPTION_128;
	public static final int ENCRYPT_RC4_128M = PdfWriter.STANDARD_ENCRYPTION_128;
	public static final int ENCRYPT_AES_128 = PdfWriter.ENCRYPTION_AES_128;
	public static final int ENCRYPT_NONE = -1;

	private static final int PERMISSION_ALL = PdfWriter.ALLOW_ASSEMBLY + PdfWriter.ALLOW_COPY + PdfWriter.ALLOW_DEGRADED_PRINTING + PdfWriter.ALLOW_FILL_IN
			+ PdfWriter.ALLOW_MODIFY_ANNOTATIONS + PdfWriter.ALLOW_MODIFY_CONTENTS + PdfWriter.ALLOW_PRINTING + PdfWriter.ALLOW_SCREENREADERS + PdfWriter.ALLOW_COPY;// muss 2 mal
	// sein, keine
	// ahnung wieso

	/**
	 * convert a string list of permission
	 * 
	 * @param strPermissions
	 * @return
	 * @throws PageException
	 */
	public static int toPermissions(String strPermissions) throws PageException {
		if (strPermissions == null) return 0;
		int permissions = 0;
		strPermissions = strPermissions.trim();
		ListUtil util = CFMLEngineFactory.getInstance().getListUtil();
		String[] arr = util.toStringArray(util.toArrayRemoveEmpty(strPermissions, ","));
		for (int i = 0; i < arr.length; i++) {
			permissions = add(permissions, toPermission(arr[i]));
		}
		return permissions;
	}

	/**
	 * convert a string defintion of a permision in a integer Constant (PdfWriter.ALLOW_XXX)
	 * 
	 * @param strPermission
	 * @return
	 * @throws PageException
	 */
	public static int toPermission(String strPermission) throws PageException {
		strPermission = strPermission.trim().toLowerCase();
		if ("allowassembly".equals(strPermission)) return PdfWriter.ALLOW_ASSEMBLY;
		else if ("none".equals(strPermission)) return 0;
		else if ("all".equals(strPermission)) return PERMISSION_ALL;
		else if ("assembly".equals(strPermission)) return PdfWriter.ALLOW_ASSEMBLY;
		else if ("documentassembly".equals(strPermission)) return PdfWriter.ALLOW_ASSEMBLY;
		else if ("allowdegradedprinting".equals(strPermission)) return PdfWriter.ALLOW_DEGRADED_PRINTING;
		else if ("degradedprinting".equals(strPermission)) return PdfWriter.ALLOW_DEGRADED_PRINTING;
		else if ("printing".equals(strPermission)) return PdfWriter.ALLOW_DEGRADED_PRINTING;
		else if ("allowfillin".equals(strPermission)) return PdfWriter.ALLOW_FILL_IN;
		else if ("fillin".equals(strPermission)) return PdfWriter.ALLOW_FILL_IN;
		else if ("fillingform".equals(strPermission)) return PdfWriter.ALLOW_FILL_IN;
		else if ("allowmodifyannotations".equals(strPermission)) return PdfWriter.ALLOW_MODIFY_ANNOTATIONS;
		else if ("modifyannotations".equals(strPermission)) return PdfWriter.ALLOW_MODIFY_ANNOTATIONS;
		else if ("allowmodifycontents".equals(strPermission)) return PdfWriter.ALLOW_MODIFY_CONTENTS;
		else if ("modifycontents".equals(strPermission)) return PdfWriter.ALLOW_MODIFY_CONTENTS;
		else if ("allowcopy".equals(strPermission)) return PdfWriter.ALLOW_COPY;
		else if ("copy".equals(strPermission)) return PdfWriter.ALLOW_COPY;
		else if ("copycontent".equals(strPermission)) return PdfWriter.ALLOW_COPY;
		else if ("allowprinting".equals(strPermission)) return PdfWriter.ALLOW_PRINTING;
		else if ("printing".equals(strPermission)) return PdfWriter.ALLOW_PRINTING;
		else if ("allowscreenreaders".equals(strPermission)) return PdfWriter.ALLOW_SCREENREADERS;
		else if ("screenreaders".equals(strPermission)) return PdfWriter.ALLOW_SCREENREADERS;

		else throw CFMLEngineFactory.getInstance().getExceptionUtil().createApplicationException("invalid permission [" + strPermission
				+ "], valid permission values are [AllowPrinting, AllowModifyContents, AllowCopy, AllowModifyAnnotations, AllowFillIn, AllowScreenReaders, AllowAssembly, AllowDegradedPrinting]");
	}

	private static int add(int permissions, int permission) {
		if (permission == 0 || (permissions & permission) > 0) return permissions;
		return permissions + permission;
	}

	/**
	 * @param docs
	 * @param os
	 * @param removePages if true, pages defined in PDFDocument will be removed, otherwise all other
	 *            pages will be removed
	 * @param version
	 * @throws PageException
	 * @throws IOException
	 * @throws DocumentException
	 */
	public static void concat(PDFStruct[] docs, OutputStream os, boolean keepBookmark, boolean removePages, boolean stopOnError, String version)
			throws PageException, IOException, DocumentException {
		Document document = null;
		PdfCopy writer = null;
		PdfReader reader;
		Set pages;
		boolean isInit = false;
		PdfImportedPage page;
		try {
			int pageOffset = 0;
			ArrayList master = new ArrayList();

			for (int i = 0; i < docs.length; i++) {
				// we create a reader for a certain document
				pages = docs[i].getPages();
				try {
					reader = docs[i].getPdfReader();
				}
				catch (Throwable t) {
					if (t instanceof ThreadDeath) throw (ThreadDeath) t;
					if (!stopOnError) continue;
					throw CFMLEngineFactory.getInstance().getCastUtil().toPageException(t);
				}
				reader.consolidateNamedDestinations();

				// we retrieve the total number of pages
				int n = reader.getNumberOfPages();
				List bookmarks = keepBookmark ? SimpleBookmark.getBookmarkList(reader) : null;
				if (bookmarks != null) {
					removeBookmarks(bookmarks, pages, removePages);
					if (pageOffset != 0) SimpleBookmark.shiftPageNumbersInRange(bookmarks, pageOffset, null);
					master.addAll(bookmarks);
				}

				if (!isInit) {
					isInit = true;
					document = new Document(reader.getPageSizeWithRotation(1));
					writer = new PdfCopy(document, os);

					if (version != null && !version.isEmpty()) writer.setPdfVersion(version);

					document.open();
				}

				for (int y = 1; y <= n; y++) {
					if (pages != null && removePages == pages.contains(Integer.valueOf(y))) {
						continue;
					}
					pageOffset++;
					page = writer.getImportedPage(reader, y);
					writer.addPage(page);
				}
				PRAcroForm form = reader.getAcroForm();
				if (form != null) writer.copyAcroForm(reader);
			}
			if (master.size() > 0) writer.setOutlines(master);

		}
		finally {
			CFMLEngineFactory.getInstance().getIOUtil().closeSilent(document);
		}
	}

	private static void removeBookmarks(List bookmarks, Set pages, boolean removePages) {
		int size = bookmarks.size();
		for (int i = size - 1; i >= 0; i--) {
			if (removeBookmarks((Map) bookmarks.get(i), pages, removePages)) bookmarks.remove(i);
		}
	}

	private static boolean removeBookmarks(Map bookmark, Set pages, boolean removePages) {
		List kids = (List) bookmark.get("Kids");
		if (kids != null) removeBookmarks(kids, pages, removePages);
		if (pages == null) return false;
		Integer page = CFMLEngineFactory.getInstance().getCastUtil().toInteger(CFMLEngineFactory.getInstance().getListUtil().first((String) bookmark.get("Page"), " ", true), -1);
		boolean inSet = pages.contains(page);
		return removePages ? inSet : !inSet;
	}

	public static String sanitizeFilename(String filename) {
		if (filename == null) return null;
		String safe = filename.replace('\\', '/');
		int lastSlash = safe.lastIndexOf('/');
		if (lastSlash >= 0) safe = safe.substring(lastSlash + 1);
		if (safe.isEmpty() || safe.equals(".") || safe.equals("..") || safe.indexOf('\0') >= 0) return null;
		return safe;
	}

	public static Set<Integer> parsePageDefinition(String strPages, int lastPageNumber) throws PageException {
		if (Util.isEmpty(strPages)) return null;
		HashSet<Integer> set = new HashSet<Integer>();
		parsePageDefinition(set, strPages, lastPageNumber);
		return set;
	}

	public static void parsePageDefinition(Set<Integer> pages, String strPages, int lastPageNumber) throws PageException {
		if (Util.isEmpty(strPages)) return;
		CFMLEngine engine = CFMLEngineFactory.getInstance();
		String[] arr = CFMLEngineFactory.getInstance().getListUtil().toStringArrayTrim(CFMLEngineFactory.getInstance().getListUtil().toArrayRemoveEmpty(strPages, ","));
		int index, from, to;
		String strFrom, strTo;
		for (int i = 0; i < arr.length; i++) {
			index = arr[i].indexOf('-');
			if (index == -1) pages.add(engine.getCastUtil().toInteger(arr[i].trim()));
			else {
				strFrom = arr[i].substring(0, index).trim();
				strTo = arr[i].substring(index + 1).trim();
				if (i == 0 && Util.isEmpty(strFrom, true)) from = 1;
				else from = engine.getCastUtil().toIntValue(strFrom);
				if (i == (arr.length - 1) && Util.isEmpty(strTo, true)) to = lastPageNumber;
				else to = engine.getCastUtil().toIntValue(strTo);

				for (int y = from; y <= to; y++) {
					pages.add(Integer.valueOf(y));
				}
			}
		}
	}

	public static void encrypt(PDFStruct doc, OutputStream os, String newUserPassword, String newOwnerPassword, int permissions, int encryption)
			throws PageException, DocumentException, IOException {
		if (Util.isEmpty(newOwnerPassword)) newOwnerPassword = newUserPassword;

		PdfReader pr = doc.getPdfReader();
		List bookmarks = SimpleBookmark.getBookmarkList(pr);
		int n = pr.getNumberOfPages();

		Document document = new Document(pr.getPageSizeWithRotation(1));
		PdfCopy writer = new PdfCopy(document, os);
		if (encryption != ENCRYPT_NONE && !Util.isEmpty(newUserPassword)) {
			byte[] user = newUserPassword.getBytes();
			byte[] owner = Util.isEmpty(newOwnerPassword) ? null : newOwnerPassword.getBytes();
			writer.setEncryption(user, owner, permissions, encryption);
		}
		document.open();

		PdfImportedPage page;
		for (int i = 1; i <= n; i++) {
			page = writer.getImportedPage(pr, i);
			writer.addPage(page);
		}
		PRAcroForm form = pr.getAcroForm();
		if (form != null) writer.copyAcroForm(pr);
		if (bookmarks != null) writer.setOutlines(bookmarks);
		document.close();
	}

	public static Map<String, String> generateGoToBookMark(String title, int page) {
		return generateGoToBookMark(title, page, 0, 731);
	}

	public static Map<String, String> generateGoToBookMark(String title, int page, int x, int y) {
		Map<String, String> map = new HashMap<String, String>();
		map.put("Title", title);
		map.put("Action", "GoTo");
		map.put("Page", page + " XYZ " + x + " " + y + " null");

		return map;
	}

	public static void setChildBookmarks(Map parent, List children) {
		Object kids = parent.get("Kids");
		if (kids instanceof List) {
			((List) kids).addAll(children);
		}
		else parent.put("Kids", children);
	}

	/**
	 * Collect bookmarks from a Flying Saucer-rendered PDF section.
	 * Explicit cfdocumentitem bookmarks use anchor ids in the body with matching
	 * &lt;head&gt;&lt;bookmarks&gt; entries and are matched from the PDF outline by title,
	 * by outline index with title override, or via named destinations; heading bookmarks come
	 * from injected metadata when htmlbookmark=true.
	 */
	public static List collectDocumentBookmarks(PdfReader reader, PDFDocument doc, boolean doHtmlBookmarks) throws IOException {
		if (!doHtmlBookmarks && !doc.hasExplicitBookmarks()) return null;

		List fromReader = SimpleBookmark.getBookmarkList(reader);
		List bookmarks = new ArrayList();
		java.util.Set<Integer> usedReaderIndexes = new java.util.HashSet<>();

		List<String[]> explicit = doc.getExplicitBookmarks();
		List<String[]> order = doc.getOutlineOrder();
		if (doHtmlBookmarks && doc.hasExplicitBookmarks() && !order.isEmpty()) {
			// explicit and heading bookmarks in the order they appear in the document
			// the outline Flying Saucer wrote has the same order, so the position is the outline index
			for (int i = 0; i < order.size(); i++) {
				String[] entry = order.get(i);
				Map bm = "explicit".equals(entry[2]) ? explicitBookmark(reader, fromReader, usedReaderIndexes, entry, i) : headingBookmark(reader, fromReader, usedReaderIndexes, entry);
				if (bm != null) bookmarks.add(bm);
			}
			return bookmarks.isEmpty() ? null : bookmarks;
		}

		if (doc.hasExplicitBookmarks()) {
			for (int i = 0; i < explicit.size(); i++) {
				Map bm = explicitBookmark(reader, fromReader, usedReaderIndexes, explicit.get(i), i);
				if (bm != null) bookmarks.add(bm);
			}
		}

		if (doHtmlBookmarks) {
			for (String[] entry: doc.getHeadingBookmarks()) {
				Map bm = headingBookmark(reader, fromReader, usedReaderIndexes, entry);
				if (bm != null) bookmarks.add(bm);
			}
		}

		return bookmarks.isEmpty() ? null : bookmarks;
	}

	private static Map explicitBookmark(PdfReader reader, List fromReader, java.util.Set<Integer> usedReaderIndexes, String[] entry, int index) throws IOException {
		Map bm = findBookmarkByTitle(fromReader, entry[0], usedReaderIndexes);
		if (bm == null && fromReader != null && index < fromReader.size()) {
			bm = new HashMap((Map) fromReader.get(index));
			bm.put("Title", entry[0]);
			usedReaderIndexes.add(Integer.valueOf(index));
		}
		if (bm == null) bm = bookmarkFromNamedDestination(reader, entry);
		return bm;
	}

	private static Map headingBookmark(PdfReader reader, List fromReader, java.util.Set<Integer> usedReaderIndexes, String[] entry) throws IOException {
		Map bm = findBookmarkByTitle(fromReader, entry[0], usedReaderIndexes);
		if (bm == null) bm = bookmarkFromNamedDestination(reader, entry);
		return bm;
	}

	private static Map bookmarkFromNamedDestination(PdfReader reader, String[] entry) throws IOException {
		int page = resolveNamedDestinationPage(reader, entry[1]);
		if (page <= 0) page = resolveNamedDestinationPage(reader, "#" + entry[1]);
		return page > 0 ? generateGoToBookMark(entry[0], page) : null;
	}

	private static Map findBookmarkByTitle(List fromReader, String title, java.util.Set<Integer> usedReaderIndexes) {
		if (fromReader == null || title == null) return null;
		for (int i = 0; i < fromReader.size(); i++) {
			if (usedReaderIndexes.contains(Integer.valueOf(i))) continue;
			Map bm = (Map) fromReader.get(i);
			if (title.equals(bm.get("Title"))) {
				usedReaderIndexes.add(Integer.valueOf(i));
				return bm;
			}
		}
		return null;
	}

	private static int resolveNamedDestinationPage(PdfReader reader, String name) throws IOException {
		java.util.HashMap<Object, Object> dests = SimpleNamedDestination.getNamedDestination(reader, false);
		if (dests == null) return -1;
		Object dest = dests.get(name);
		if (dest == null) {
			for (java.util.Map.Entry<Object, Object> entry: dests.entrySet()) {
				String key = entry.getKey() instanceof PdfString ? ((PdfString) entry.getKey()).toString() : String.valueOf(entry.getKey());
				if (name.equals(key)) {
					dest = entry.getValue();
					break;
				}
			}
		}
		if (dest == null) return -1;
		if (dest instanceof String) {
			String ref = (String) dest;
			for (int p = 1; p <= reader.getNumberOfPages(); p++) {
				if (ref.equals(reader.getPageOrigRef(p).toString())) return p;
			}
		}
		if (dest instanceof PdfArray) {
			PdfArray arr = (PdfArray) dest;
			if (arr.size() == 0) return -1;
			PdfObject pageObj = arr.getPdfObject(0);
			if (pageObj instanceof PRIndirectReference) {
				for (int p = 1; p <= reader.getNumberOfPages(); p++) {
					if (pageObj.equals(reader.getPageOrigRef(p))) return p;
				}
			}
		}
		return -1;
	}

	public static PdfReader toPdfReader(PageContext pc, Object value, String password) throws IOException, PageException {
		if (value instanceof PdfReader) return (PdfReader) value;
		if (value instanceof PDFStruct) return ((PDFStruct) value).getPdfReader();
		CFMLEngine engine = CFMLEngineFactory.getInstance();
		if (engine.getDecisionUtil().isBinary(value)) {
			if (password != null) return new PdfReader(engine.getCastUtil().toBinary(value), password.getBytes());
			return new PdfReader(engine.getCastUtil().toBinary(value));
		}
		if (value instanceof Resource) {
			if (password != null) return new PdfReader(toBytes((Resource) value), password.getBytes());
			return new PdfReader(toBytes((Resource) value));
		}
		if (value instanceof String) {
			Resource res = engine.getResourceUtil().toResourceExisting(pc, (String) value);
			if (password != null) return new PdfReader(toBytes(res), password.getBytes());
			return new PdfReader(toBytes(res));
		}
		throw engine.getExceptionUtil().createCasterException(value, PdfReader.class);
	}

	public static byte[] toBytes(Resource res) throws IOException {
		ByteArrayOutputStream baos = new ByteArrayOutputStream();
		CFMLEngineFactory.getInstance().getIOUtil().copy(res.getInputStream(), baos, true, true);
		return baos.toByteArray();
	}

	public static BufferedImage toImage(PDFStruct doc) throws PageException, IOException {
		try (PDDocument pdDoc = doc.toPDDocument()) {
			return new PDFRenderer(pdDoc).renderImage(0, 1); // 0 is page number, 1 is scale
		}
	}

	public static void writeImages(byte[] input, Set pages, Resource outputDirectory, String prefix, String format, int scale, boolean overwrite, boolean goodQuality,
			boolean transparent) throws PageException, IOException {
		// TODO PDF2Image.getInstance().writeImages(input, pages, outputDirectory, prefix, format, scale,
		// overwrite, goodQuality, transparent);
	}

	public static Object extractText(PDFStruct doc, Set<Integer> pageNumbers, int type, Resource destination) throws IOException, InvalidPasswordException {
		CFMLEngine engine = CFMLEngineFactory.getInstance();
		StringBuilder sb = new StringBuilder();
		try (PDDocument pdDoc = doc.toPDDocument()) {
			int n = pdDoc.getNumberOfPages();
			Iterator<Integer> it = pageNumbers.iterator();
			int p;
			PDFTextStripper stripper = new PDFTextStripper();
			stripper.setSortByPosition(true);
			if (destination != null) stripper.setLineSeparator(" ");

			if (type == Constants.TYPE_XML) {
				sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
				sb.append("<DocText>");
				sb.append("<TextPerPage>");
			}

			while (it.hasNext()) {
				p = it.next();
				if (p > n) throw new RuntimeException("pdf page size [" + p + "] out of range, maximum page size is [" + n + "]");
				// extract a single page straight from the document, no temporary PDDocument needed
				stripper.setStartPage(p);
				stripper.setEndPage(p);
				String text = stripper.getText(pdDoc);
				if (type == Constants.TYPE_XML) {
					sb.append("<page pagenumber=\"").append(p).append("\">");
					sb.append(escapeXml(text));
					sb.append("</page>");
				}
				else sb.append(text);
			}
			if (type == Constants.TYPE_XML) {
				sb.append("</TextPerPage>");
				sb.append("</DocText>");
			}
		}

		if (destination != null) engine.getIOUtil().copy(new ByteArrayInputStream(sb.toString().getBytes("UTF-8")), destination, true);
		return sb.toString();
	}

	/**
	 * Escapes text for an XML text node, and drops characters XML 1.0 does not allow (e.g. control
	 * characters that some PDFs contain).
	 */
	static String escapeXml(String text) {
		if (text == null) return "";
		StringBuilder sb = new StringBuilder(text.length());
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			switch (c) {
			case '&':
				sb.append("&amp;");
				break;
			case '<':
				sb.append("&lt;");
				break;
			case '>':
				sb.append("&gt;");
				break;
			case '"':
				sb.append("&quot;");
				break;
			case '\'':
				sb.append("&apos;");
				break;
			default:
				if (c == 0x9 || c == 0xA || c == 0xD || (c >= 0x20 && c <= 0xD7FF) || (c >= 0xE000 && c <= 0xFFFD) || Character.isSurrogate(c)) sb.append(c);
			}
		}
		return sb.toString();
	}

	public static void thumbnail(PageContext pc, PDFStruct doc, String destination, Set<Integer> pageNumbers, String format, String imagePrefix, int scale, boolean overwrite)
			throws IOException {

		CFMLEngine engine = CFMLEngineFactory.getInstance();

		try (PDDocument pdDoc = doc.toPDDocument()) {
			int n = pdDoc.getNumberOfPages();
			Iterator<Integer> it = pageNumbers.iterator();
			int p;

			PDFRenderer pdfRender = new PDFRenderer(pdDoc);
			// LDEV-6446 decode page images near the thumbnail resolution instead of at full size
			pdfRender.setSubsamplingAllowed(true);

			while (it.hasNext()) {
				p = it.next();

				if (p > n) throw new RuntimeException("pdf page size [" + p + "] out of range, maximum page size is [" + n + "]");

				// thumbnail image file destination
				String imageDestination = destination + "/" + imagePrefix + "_page_" + p + "." + format;

				BufferedImage thumbnailImage = pdfRender.renderImageWithDPI(p - 1, scale);
				ByteArrayOutputStream baos = new ByteArrayOutputStream();
				ImageIO.write(thumbnailImage, format, baos); // this one not support .tiff format
				Resource res = engine.getResourceUtil().toResourceNotExisting(pc, imageDestination);
				if (res.exists() && !overwrite) throw new RuntimeException("Thumbnail image file already exists [" + imageDestination + "] and overwrite was false");
				engine.getIOUtil().copy(new ByteArrayInputStream(baos.toByteArray()), res, true);
			}
		}
	}

	public static void extractImages(PageContext pc, PDFStruct doc, Set<Integer> pageNumbers, Resource destination, String imagePrefix, String format, boolean overwrite)
			throws IOException, InvalidPasswordException, PageException {

		try (PDDocument pdDoc = doc.toPDDocument()) {
			int n = pdDoc.getNumberOfPages();
			Iterator<Integer> it = pageNumbers.iterator();
			int p;
			PDPageTree pages = pdDoc.getPages();
			int i = 1;
			while (it.hasNext()) {
				p = it.next();
				if (p > n) throw new RuntimeException("pdf page size [" + p + "] out of range, maximum page size is [" + n + "]");
				PDResources pdResources = pages.get(p - 1).getResources();

				// workjaround, getXObjectNames() returns images in reverse order
				ArrayList<COSName> xObjectNamesReversed = new ArrayList<>();
				for (COSName name: pdResources.getXObjectNames()) {
					xObjectNamesReversed.add(name);
				}
				Collections.reverse(xObjectNamesReversed);

				for (COSName name: xObjectNamesReversed) {
					PDXObject o = pdResources.getXObject(name);

					if (o instanceof PDImageXObject) {
						PDImageXObject image = (PDImageXObject) o;
						String filename = destination + "/" + imagePrefix + "-" + i + "." + format;
						CFMLEngine engine = CFMLEngineFactory.getInstance();
						Resource res = engine.getResourceUtil().toResourceNotExisting(pc, filename);
						if (res.exists() && !overwrite) throw new RuntimeException("image file already exists [" + filename + "] and overwrite was false");
						ByteArrayOutputStream baos = new ByteArrayOutputStream();
						ImageIO.write(image.getImage(), format, baos);
						CFMLEngineFactory.getInstance().getIOUtil().copy(new ByteArrayInputStream(baos.toByteArray()), res.getOutputStream(), true, true);
						i++;
					}
				}
			}
		}
	}

	public static Object extractBookmarks(PageContext pc, PdfReader reader) throws IOException, InvalidPasswordException, PageException {
		List<Map<String, Object>> pdfBookmarks = SimpleBookmark.getBookmarkList(reader);
		Array bookmarks = CFMLEngineFactory.getInstance().getCreationUtil().createArray();
		if (pdfBookmarks != null) {
			_extractBookmarks(pdfBookmarks, bookmarks);
		}
		return bookmarks;
	}

	private static void _extractBookmarks(List<Map<String, Object>> pdfBookmarks, Array bookmarks) throws PageException {
		for (Map<String, Object> bm: pdfBookmarks) {
			Struct sct = CFMLEngineFactory.getInstance().getCreationUtil().createStruct();
			sct.set("Title", (bm.get("Title")));
			String page = (String) bm.get("Page"); // space delimited list: pagenumber destination x-coord y-coord zoomlevel
			String[] pageParts = page.split(" ");
			sct.setEL("PageNumber", Integer.parseInt(pageParts[0]));
			sct.setEL("Page", page);
			sct.setEL("Action", (bm.get("Action")));
			// sct.setEL("bm", CFMLEngineFactory.getInstance().getCastUtil().toStruct(bm));
			bookmarks.appendEL(sct);
			@SuppressWarnings("unchecked")
			List<Map<String, Object>> kids = (List<Map<String, Object>>) bm.get("Kids");
			if (kids != null) {
				_extractBookmarks(kids, bookmarks);
			}
		}
	}

}
