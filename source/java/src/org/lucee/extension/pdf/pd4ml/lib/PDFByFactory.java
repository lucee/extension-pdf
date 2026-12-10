package org.lucee.extension.pdf.pd4ml.lib;

import lucee.commons.io.log.Log;
import lucee.runtime.config.Config;
import lucee.runtime.exp.PageException;

public class PDFByFactory {
	private static Object token = new Object();
	private static PDFBy instance;

	public static PDFBy getInstance(Config config) throws PageException {
		if (instance == null) {
			synchronized (token) {
				if (instance == null) {
					Log log = config.getLog("application");
					try {
						instance = new PDFByReflection(config);
						log.info("PDF", "using PD4ML via reflection from system Classloader");
					}
					catch (Throwable t) {
						if (t instanceof ThreadDeath) throw (ThreadDeath) t;
						instance = new PDFByInnerReflection(config);
						log.info("PDF", "failed to load PD4ML via system classloader, using bundled version instead");
					}

				}
			}
		}
		PDFBy pdf = instance.newInstance();
		// every render gets a new PD4ML instance, the license (if any) is applied to each of them
		pdf.applyLicense(config);
		return pdf;
	}
}
