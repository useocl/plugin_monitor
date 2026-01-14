/**
 * 
 */
package org.tzi.use.plugins.monitor;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.net.*;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import org.tzi.use.config.Options;
import org.tzi.use.plugins.monitor.vm.adapter.VMAdapter;
import org.tzi.use.plugins.monitor.vm.adapter.jvm.JVMAdapter;

/**
 * Registry for available VM adapters.
 *
 * @author Lars Hamann
 */
public class AdapterRegistry {
	
	private static VMAdapter[] adapters = null;
	
	public VMAdapter[] loadAvailableAdapter() {
		
		if (adapters != null)
			return adapters;
		
		List<VMAdapter> result = new ArrayList<>();
		
		// Built-in is JVMAdapter
		result.add(new JVMAdapter());		
		
		// Read all jars that are named "MonitorAdapter_*.jar"
		File pluginDir;

		pluginDir = new File(Options.pluginDir.resolve("monitor_adapter" ).toUri());

		if (!pluginDir.exists())
			return result.toArray(new VMAdapter[1]);
		
		File[] adapterJars = pluginDir.listFiles((dir, name) -> name.startsWith("MonitorAdapter_") && name.endsWith(".jar"));

        assert adapterJars != null;
        URL[] jarURLs = new URL[adapterJars.length];
		for (int i = 0; i < adapterJars.length; ++i) {
			try {
				jarURLs[i] = adapterJars[i].toURI().toURL();
			} catch (MalformedURLException ignored) { }
		}
		
		ClassLoader loader = URLClassLoader.newInstance( jarURLs, getClass().getClassLoader());
		
		for (File file : adapterJars) {

			try (JarFile jarFile = new JarFile(file)) {
				Enumeration<JarEntry> enumEntries = jarFile.entries();
				while (enumEntries.hasMoreElements()) {
					JarEntry entry = enumEntries.nextElement();
					if (!entry.isDirectory() && entry.getName().endsWith(".class")) {
						String rawName = entry.getName();
						if (rawName.startsWith("META-INF/versions/")) {
							// Remove "META-INF/versions/<version>/"
							rawName = rawName.substring(rawName.indexOf('/', "META-INF/versions/".length()) + 1);
						}
						String className = rawName.replace('/', '.').replace(".class", "");
						// Skip descriptor classes
						if (className.endsWith("module-info") || className.endsWith("package-info")) {
							continue;
						}
						try {
							Class<?> clazz = Class.forName(className, true, loader);
							Class<? extends VMAdapter> adapterClass = clazz.asSubclass(VMAdapter.class);

							Constructor<? extends VMAdapter> ctor = adapterClass.getConstructor();
							VMAdapter adapter = ctor.newInstance();
							result.add(adapter);
						} catch (ClassNotFoundException | InvocationTargetException | ClassCastException |
								 IllegalAccessException | InstantiationException | IllegalArgumentException |
								 NoSuchMethodException | SecurityException ignored) {
						}
					}

				}
			} catch (IOException ignore) { }
        }
		
		adapters = result.toArray(new VMAdapter[0]);
		return adapters;
	}

	/**
	 * Returns the adapter with the given name or null if no such adapter is available.
	 * @param name The name of the adapter.
	 */
	public VMAdapter getAdapterByName(String name) {
		VMAdapter[] adapter = loadAvailableAdapter();
        for (VMAdapter vmAdapter : adapter) {
            if (vmAdapter.toString().equals(name))
                return vmAdapter;
        }
		
		return null;
	}
	
}
