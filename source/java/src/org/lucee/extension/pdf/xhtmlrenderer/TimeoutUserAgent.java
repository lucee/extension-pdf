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

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URLConnection;
import java.util.HashSet;
import java.util.Set;

import javax.imageio.ImageIO;

import org.openpdf.text.BadElementException;
import org.openpdf.text.Image;
import org.xhtmlrenderer.extend.FSImage;
import org.xhtmlrenderer.pdf.ITextFSImage;
import org.xhtmlrenderer.pdf.ITextOutputDevice;
import org.xhtmlrenderer.pdf.ITextUserAgent;
import org.xhtmlrenderer.resource.ImageResource;
import org.xhtmlrenderer.util.ImageUtil;

import lucee.commons.io.log.Log;
import lucee.runtime.PageContext;

/**
 * Flying Saucer user agent that sets a connect and read timeout on every connection it opens
 * (stylesheets, images, ...), falls back to ImageIO for image formats OpenPDF cannot decode
 * directly (such as WebP), and logs a warning when an image still cannot be loaded.
 */
public class TimeoutUserAgent extends ITextUserAgent {

	private final int dotsPerPixel;
	private final int timeoutMillis;
	private final PageContext pc;
	private final Set<String> failedImageUris = new HashSet<>();

	private boolean capturingImage;
	private byte[] lastImageBytes;
	private Throwable lastOpenError;

	public TimeoutUserAgent(ITextOutputDevice outputDevice, int dotsPerPixel, int timeoutMillis) {
		this(outputDevice, dotsPerPixel, timeoutMillis, null);
	}

	public TimeoutUserAgent(ITextOutputDevice outputDevice, int dotsPerPixel, int timeoutMillis, PageContext pc) {
		super(outputDevice, dotsPerPixel);
		this.dotsPerPixel = dotsPerPixel;
		this.timeoutMillis = timeoutMillis;
		this.pc = pc;
	}

	@Override
	public ImageResource getImageResource(String uriStr) {
		if (uriStr == null) return super.getImageResource(null);

		String originalUri = uriStr;
		boolean isDataUri = ImageUtil.isEmbeddedBase64Image(uriStr);
		String resolvedUri = isDataUri ? uriStr : resolveURI(uriStr);

		if (failedImageUris.contains(originalUri)) {
			return new ImageResource(resolvedUri, null);
		}

		ImageResource res;
		byte[] capturedBytes;
		Throwable openError;
		capturingImage = true;
		lastImageBytes = null;
		lastOpenError = null;
		try {
			res = super.getImageResource(uriStr);
		}
		finally {
			capturingImage = false;
			capturedBytes = lastImageBytes;
			openError = lastOpenError;
			lastImageBytes = null;
			lastOpenError = null;
		}

		if (res != null && res.getImage() != null) {
			return res;
		}

		String logUri = resolvedUri != null ? resolvedUri : originalUri;
		if (openError != null) {
			failedImageUris.add(originalUri);
			logImageWarning(logUri, openError.getMessage(), openError);
			return res != null ? res : new ImageResource(resolvedUri, null);
		}

		byte[] bytes = capturedBytes;
		if (isDataUri) {
			try {
				bytes = ImageUtil.getEmbeddedBase64Image(uriStr);
			}
			catch (Exception e) {
				failedImageUris.add(originalUri);
				logImageWarning(logUri, "invalid base64 image data", e);
				return res != null ? res : new ImageResource(resolvedUri, null);
			}
		}

		if (bytes == null || bytes.length == 0) {
			failedImageUris.add(originalUri);
			logImageWarning(logUri, "empty or unreadable image stream", null);
			return res != null ? res : new ImageResource(resolvedUri, null);
		}

		try {
			Image image = decodeWithImageIO(bytes);
			if (image != null) {
				scaleToOutputResolution(image);
				ITextFSImage fsImage = new ITextFSImage(image);
				ImageResource fallback = new ImageResource(resolvedUri, fsImage);
				_imageCache.put(originalUri, fallback);
				return new ImageResource(resolvedUri, (FSImage) fsImage.clone());
			}
			failedImageUris.add(originalUri);
			logImageWarning(logUri, "unsupported or invalid image format", null);
		}
		catch (Exception e) {
			failedImageUris.add(originalUri);
			logImageWarning(logUri, e.getMessage(), e);
		}

		return res != null ? res : new ImageResource(resolvedUri, null);
	}

	@Override
	protected InputStream resolveAndOpenStream(String uri) {
		if (!capturingImage) return super.resolveAndOpenStream(uri);
		String resolved = resolveURI(uri);
		if (resolved == null) {
			lastOpenError = new IOException("Could not resolve URI: " + uri);
			return null;
		}
		try (InputStream is = openStream(resolved)) {
			if (is == null) return null;
			byte[] bytes = is.readAllBytes();
			lastImageBytes = bytes;
			return new ByteArrayInputStream(bytes);
		}
		catch (IOException e) {
			lastOpenError = e;
			return null;
		}
	}

	private static Image decodeWithImageIO(byte[] bytes) throws IOException, BadElementException {
		BufferedImage buffered = ImageIO.read(new ByteArrayInputStream(bytes));
		if (buffered == null) return null;
		ByteArrayOutputStream baos = new ByteArrayOutputStream();
		if (ImageIO.write(buffered, "png", baos) && baos.size() > 0) {
			return Image.getInstance(baos.toByteArray());
		}
		return Image.getInstance(buffered, null);
	}

	private void scaleToOutputResolution(Image image) {
		float factor = dotsPerPixel;
		if (factor != 1.0f) {
			image.scaleAbsolute(image.getPlainWidth() * factor, image.getPlainHeight() * factor);
		}
	}

	private void logImageWarning(String uri, String reason, Throwable cause) {
		Log log = FSPDFDocument.getPdfLog(pc);
		if (log == null) return;
		String displayUri = formatUriForLog(uri);
		String msg = "cfdocument: failed to load image [" + displayUri + "]";
		if (reason != null && !reason.isEmpty()) msg += ": " + reason;
		if (cause != null) log.log(Log.LEVEL_WARN, "pdf", msg, cause);
		else log.log(Log.LEVEL_WARN, "pdf", msg);
	}

	private static String formatUriForLog(String uri) {
		if (uri == null) return "";
		if (uri.startsWith("data:") && uri.length() > 120) {
			return uri.substring(0, 120) + "...";
		}
		return uri;
	}

	@Override
	protected URLConnection onHttpConnection(HttpURLConnection conn) throws IOException {
		// called by openConnection before the request is sent (getResponseCode), so the timeouts apply
		applyTimeout(conn);
		URLConnection result = super.onHttpConnection(conn);
		// a redirect returns a new, not yet connected connection
		applyTimeout(result);
		return result;
	}

	private void applyTimeout(URLConnection conn) {
		if (conn != null && timeoutMillis > 0) {
			conn.setConnectTimeout(timeoutMillis);
			conn.setReadTimeout(timeoutMillis);
		}
	}
}
