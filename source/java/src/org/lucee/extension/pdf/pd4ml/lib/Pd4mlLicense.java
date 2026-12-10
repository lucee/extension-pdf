package org.lucee.extension.pdf.pd4ml.lib;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.concurrent.ConcurrentHashMap;

import lucee.commons.io.log.Log;
import lucee.commons.io.res.Resource;
import lucee.runtime.config.Config;
import lucee.runtime.config.ConfigWeb;

/**
 * Resolves an optional PD4ML v4 license (LDEV-7118) and applies it to every new PD4ML instance used
 * by the classic engine.
 * 
 * Sources, first one found wins:
 * <ol>
 * <li>system property <code>lucee.pdf.pd4ml.license</code></li>
 * <li>environment variable <code>LUCEE_PDF_PD4ML_LICENSE</code></li>
 * <li><code>pd4ml.lic</code> in the server context directory</li>
 * <li><code>pd4ml.lic</code> in the web context directory</li>
 * </ol>
 * The server wide sources (1-3) are resolved once per JVM, the web context file is resolved once per
 * web context. The license value is never logged.
 */
public final class Pd4mlLicense {

	public static final String PROPERTY_NAME = "lucee.pdf.pd4ml.license";
	public static final String ENV_NAME = "LUCEE_PDF_PD4ML_LICENSE";
	public static final String FILE_NAME = "pd4ml.lic";

	public static final String SRC_PROPERTY = "system property " + PROPERTY_NAME;
	public static final String SRC_ENV = "environment variable " + ENV_NAME;
	public static final String SRC_SERVER = FILE_NAME + " in the server context directory";
	public static final String SRC_WEB = FILE_NAME + " in the web context directory";

	private static final String LOG_TYPE = "PDF";
	private static final int MAX_SIZE = 1024 * 1024;
	private static final int URL_TIMEOUT = 10000;
	private static final Charset UTF8 = Charset.forName("UTF-8");

	private static final Object token = new Object();
	private static volatile Resolved server; // server wide sources, resolved once
	private static final ConcurrentHashMap<String, Resolved> web = new ConcurrentHashMap<String, Resolved>();

	// cached reflection handles, the PD4ML classes are the same for the lifetime of the extension
	private static volatile Handles handles;

	/**
	 * The outcome of looking for a license. Never exposes the license value in toString.
	 */
	public static final class Resolved {
		private static final Resolved NONE = new Resolved(null, null, false);

		private final String source;
		private final String value;
		private final boolean unreadable;
		// state while applying, to log only once and to stop retrying a license that is rejected
		private volatile boolean announced;
		private volatile boolean rejected;

		private Resolved(String source, String value, boolean unreadable) {
			this.source = source;
			this.value = value;
			this.unreadable = unreadable;
		}

		public boolean isConfigured() {
			return source != null;
		}

		/** true if a source is configured but did not provide a usable license */
		public boolean isUnreadable() {
			return unreadable;
		}

		public String getSource() {
			return source;
		}

		/** the license itself, for applying only, never log this */
		public String getValue() {
			return value;
		}

		@Override
		public String toString() {
			return "Pd4mlLicense[" + (source == null ? "none" : source) + "]";
		}
	}

	private Pd4mlLicense() {
	}

	/**
	 * Applies the configured license (if any) to a new PD4ML wrapper instance. Never throws, a missing
	 * or invalid license just leaves PD4ML in evaluation mode.
	 * 
	 * @param config the config of the current request
	 * @param pd4ml an instance of org.zefer.pd4ml.PD4ML
	 */
	static void apply(Config config, Object pd4ml) {
		Resolved r = null;
		try {
			r = resolve(config);
			if (!r.isConfigured() || r.isUnreadable() || r.rejected) return;

			if (!applyValue(pd4ml, r.value)) {
				r.rejected = true;
				warn(config, "PD4ML license from " + r.source + " was not accepted by PD4ML, continuing in evaluation mode");
			}
			else if (!r.announced) {
				r.announced = true;
				info(config, "PD4ML license applied from " + r.source);
			}
		}
		catch (Throwable t) {
			if (t instanceof ThreadDeath) throw (ThreadDeath) t;
			// only the exception type, a message could contain the license
			if (r != null) r.rejected = true;
			warn(config, "failed to apply the PD4ML license" + (r != null && r.source != null ? " from " + r.source : "") + " (" + t.getClass().getName()
					+ "), continuing in evaluation mode");
		}
	}

	private static Resolved resolve(Config config) {
		Resolved s = server;
		if (s == null) {
			synchronized (token) {
				s = server;
				if (s == null) {
					s = resolve(System.getProperty(PROPERTY_NAME), System.getenv(ENV_NAME), serverDir(config), null);
					server = s;
					if (s.isConfigured() && s.isUnreadable()) warn(config, "PD4ML license configured in " + s.source + " could not be read, continuing in evaluation mode");
				}
			}
		}
		if (s.isConfigured()) return s;

		// optional, license file in the web context, resolved once per web context
		if (!(config instanceof ConfigWeb)) return s;
		Resource dir = config.getConfigDir();
		if (dir == null) return s;
		String key = dir.getAbsolutePath();
		Resolved w = web.get(key);
		if (w == null) {
			synchronized (token) {
				w = web.get(key);
				if (w == null) {
					w = resolve(null, null, null, toFile(dir));
					web.put(key, w);
					if (w.isConfigured() && w.isUnreadable()) warn(config, "PD4ML license configured in " + w.source + " could not be read, continuing in evaluation mode");
				}
			}
		}
		return w;
	}

	/**
	 * Looks at the sources in order, the first source that is set wins, even if it turns out to be
	 * unusable (no fall through to a lower priority source).
	 * 
	 * @param propValue value of the system property or null
	 * @param envValue value of the environment variable or null
	 * @param serverDir the server context directory or null
	 * @param webDir the web context directory or null
	 */
	public static Resolved resolve(String propValue, String envValue, File serverDir, File webDir) {
		Resolved r = fromValue(SRC_PROPERTY, propValue);
		if (r != null) return r;
		r = fromValue(SRC_ENV, envValue);
		if (r != null) return r;
		r = fromFile(SRC_SERVER, serverDir);
		if (r != null) return r;
		r = fromFile(SRC_WEB, webDir);
		if (r != null) return r;
		return Resolved.NONE;
	}

	private static Resolved fromValue(String source, String value) {
		if (value == null) return null;
		value = value.trim();
		if (value.isEmpty()) return null;
		try {
			if (isLocation(value)) {
				String content = readLocation(value);
				if (content.isEmpty()) return new Resolved(source, null, true);
				return new Resolved(source, content, false);
			}
			return new Resolved(source, value, false);
		}
		catch (Exception e) {
			return new Resolved(source, null, true);
		}
	}

	private static Resolved fromFile(String source, File dir) {
		if (dir == null) return null;
		File f = new File(dir, FILE_NAME);
		if (!f.isFile()) return null;
		try {
			String content = new String(readBytes(Files.newInputStream(f.toPath())), UTF8).trim();
			if (content.isEmpty()) return new Resolved(source, null, true);
			return new Resolved(source, content, false);
		}
		catch (Exception e) {
			return new Resolved(source, null, true);
		}
	}

	/**
	 * a value is a location (file path or URL) if it is a single line and either is a URL, ends with
	 * .lic or points to an existing file. Everything else is treated as the license itself.
	 */
	static boolean isLocation(String value) {
		if (value.indexOf('\n') != -1 || value.indexOf('\r') != -1) return false;
		String lc = value.toLowerCase();
		if (lc.startsWith("http://") || lc.startsWith("https://") || lc.startsWith("file:")) return true;
		if (lc.endsWith(".lic")) return true;
		try {
			return new File(value).isFile();
		}
		catch (Exception e) {
			return false;
		}
	}

	private static String readLocation(String value) throws IOException {
		String lc = value.toLowerCase();
		InputStream is;
		if (lc.startsWith("http://") || lc.startsWith("https://") || lc.startsWith("file:")) {
			URLConnection conn = new URL(value).openConnection();
			conn.setConnectTimeout(URL_TIMEOUT);
			conn.setReadTimeout(URL_TIMEOUT);
			is = conn.getInputStream();
		}
		else {
			is = Files.newInputStream(new File(value).toPath());
		}
		return new String(readBytes(is), UTF8).trim();
	}

	private static byte[] readBytes(InputStream is) throws IOException {
		try {
			ByteArrayOutputStream baos = new ByteArrayOutputStream();
			byte[] buf = new byte[4096];
			int len;
			while ((len = is.read(buf)) != -1) {
				baos.write(buf, 0, len);
				if (baos.size() > MAX_SIZE) throw new IOException("license file too large");
			}
			return baos.toByteArray();
		}
		finally {
			is.close();
		}
	}

	private static File serverDir(Config config) {
		Resource dir = null;
		try {
			if (config instanceof ConfigWeb) dir = ((ConfigWeb) config).getConfigServerDir();
			else dir = config.getConfigDir();
		}
		catch (Throwable t) {
			if (t instanceof ThreadDeath) throw (ThreadDeath) t;
		}
		return toFile(dir);
	}

	private static File toFile(Resource res) {
		if (res == null) return null;
		return new File(res.getAbsolutePath());
	}

	/**
	 * calls com.pd4ml.PD4ML.applyLicense(String) on the public field pd4mlNew of
	 * org.zefer.pd4ml.PD4ML
	 */
	private static boolean applyValue(Object pd4ml, String license) throws Exception {
		Handles h = handles;
		if (h == null || h.wrapperClass != pd4ml.getClass()) {
			Field f = pd4ml.getClass().getField("pd4mlNew");
			Object inner = f.get(pd4ml);
			Method m = inner.getClass().getMethod("applyLicense", String.class);
			h = new Handles(pd4ml.getClass(), f, m);
			handles = h;
		}
		Object inner = h.field.get(pd4ml);
		return Boolean.TRUE.equals(h.method.invoke(inner, license));
	}

	private static final class Handles {
		private final Class<?> wrapperClass;
		private final Field field;
		private final Method method;

		private Handles(Class<?> wrapperClass, Field field, Method method) {
			this.wrapperClass = wrapperClass;
			this.field = field;
			this.method = method;
		}
	}

	private static void info(Config config, String msg) {
		Log log = config.getLog("application");
		if (log != null) log.info(LOG_TYPE, msg);
	}

	private static void warn(Config config, String msg) {
		Log log = config.getLog("application");
		if (log != null) log.warn(LOG_TYPE, msg);
	}
}
