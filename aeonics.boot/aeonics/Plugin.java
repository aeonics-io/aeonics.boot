package aeonics;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.ModuleLayer.Controller;
import java.lang.module.Configuration;
import java.lang.module.ModuleDescriptor;
import java.lang.module.ModuleFinder;
import java.lang.module.ModuleReader;
import java.lang.module.ModuleReference;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.ServiceLoader.Provider;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/**
 * This class serves as a service provider for the system extension plugins.
 * Implementations of this class are intended to be used as service providers in the
 * context of the Java module system's 'uses' directive.
 *
 * <p>Plugins wishing to provide an implementation of this service should declare it
 * using 'provides' directive in their module-info.java file and provide a parameterless constructor.</p>
 * 
 * <p><b>Note:</b> only one Plugin is supported per java module</p>
 * 
 * <p>All 'requires' and 'export' directives from the module-info.java file
 * can be used to manage inter-plugin communication.</p>
 * 
 * <p>Example module declaration:</p>
 * <pre>module my.module {
 *     requires aeonics.boot;
 *     provides aeonics.Plugin with my.MyPlugin;
 * }</pre>
 * 
 * <p>In order for the plugin lifecycle to proceed properly, it is important that nothing happens in the constructor.
 * The {@link #start()} method will be called when all plugins are preloaded in the system.</p>
 * 
 * <p>Example plugin implementation:</p>
 * <pre>public class MyPlugin extends Plugin {
 *     public String summary() { return "My Plugin v1.0"; }
 *     public String description() { return "This is my plugin"; }
 *     public void start() {
 *         Lifecycle.on(Lifecycle.Phase.LOAD, Callback.once(() -&gt; {
 *             ...
 *         }));
 *     }
 * }</pre>
 */
public abstract class Plugin
{
	/**
	 * Returns this plugin name.
	 * The plugin name is equal to the name of the java module that provides it.
	 * @return the plugin name
	 */
	public final String name() { return this.getClass().getModule().getName(); }
	
	/**
	 * Returns this plugin summary.
	 * @return the plugin summary
	 */
	public abstract String summary();
	
	/**
	 * Returns this plugin description.
	 * @return the plugin description
	 */
	public abstract String description();
	
	/**
	 * This method is called once at boot. You should register your callback functions for the lifecycle events in this method.
	 * <p>Plugins are started after the plugins their module requires, and by module name otherwise, so the handlers
	 * a plugin registers for a phase run after those of the plugins it requires. A dependency that is not a module
	 * requires (for instance on the managers, which any plugin may provide) is not ordered: do that work in a later
	 * stage of the phase (before, on, after) or in a later phase.</p>
	 */
	protected abstract void start();
	
	// =========================================
	//
	// PLUGIN LOADER
	//
	// =========================================
	
	private static List<Plugin> plugins = null;
	private static ModuleLayer pluginLayer = null;
	private static AtomicBoolean initialized = new AtomicBoolean(false);

	// package name -> the module holding it, for every module of the plugin layer and the boot module
	private static Map<String, Module> packages = Collections.emptyMap();
	// plugin module name -> the class entries of its jar ("a/b/C.class")
	private static Map<String, Set<String>> classes = Collections.emptyMap();
	
	/**
	 * Initializes the plugin loading mechanism.
	 */
	public static void initialize()
	{
		if( !initialized.compareAndSet(false, true) ) return;
		long loadStart = System.currentTimeMillis();
		
		String path = System.getProperty("AEONICS_PLUGIN__PATH");
		if( path == null || path.isBlank() ) path = System.getenv("AEONICS_PLUGIN__PATH");
		if( path == null || path.isBlank() ) path = "plugins";
		
		ModuleFinder pluginsFinder = ModuleFinder.of(Paths.get(path));
		
		Set<String> pluginNames = pluginsFinder
	        .findAll()
	        .stream()
	        .map(ModuleReference::descriptor)
	        .map(ModuleDescriptor::name)
	        .collect(Collectors.toSet());
		
		Configuration pluginsConfiguration = ModuleLayer
	        .boot()
	        .configuration()
	        .resolve(pluginsFinder, ModuleFinder.of(), pluginNames);

		Controller pluginController = ModuleLayer.defineModulesWithManyLoaders(pluginsConfiguration, List.of(ModuleLayer.boot()), new SharedPluginClassLoader());
		pluginLayer = pluginController.layer();

		for( String name : pluginNames )
		{
			Module m = pluginLayer.findModule(name).orElse(null);
			if( m != null )
				enableNativeAccess(pluginController, m);
		}

		// the index must exist before the first plugin class is loaded
		long indexStart = System.currentTimeMillis();
		index(pluginsConfiguration);
		long indexStop = System.currentTimeMillis();

		plugins = ServiceLoader
	        .load(pluginLayer, Plugin.class)
	        .stream()
	        .map(Provider::get)
	        .collect(Collectors.toCollection(ArrayList::new));
		long loadStop = System.currentTimeMillis();
		
		// the lifecycle handlers of each phase run in the order the plugins register them:
		// start a plugin after the plugins it requires, and by name otherwise, the same way on every boot
		Map<String, Integer> order = new HashMap<>();
		for( String name : startOrder(pluginsConfiguration, pluginNames) )
			order.put(name, order.size());
		plugins.sort(Comparator.comparingInt(p -> order.getOrDefault(p.getClass().getModule().getName(), Integer.MAX_VALUE)));
		
		System.out.println("{\"date\": " + System.currentTimeMillis() + ", \"level\": 800, \"type\": \"aeonics.Boot\", \"message\": \"" + plugins.size() + " plugins loaded in " + (loadStop-loadStart) + "ms, indexed in " + (indexStop-indexStart) + "ms.\"}");
		
		plugins
			.forEach(p -> { try { p.start(); } catch(Exception e) { e.printStackTrace(); } });
		
		// add the boot plugin to the list
		plugins.add(Boot.INSTANCE);
	}
	
	/**
	 * Orders the plugin modules so that every module comes after the plugin modules it requires.
	 * Modules with no such constraint between them are ordered by name.
	 * @param configuration the resolved plugin configuration
	 * @param names the plugin module names
	 * @return the module names in start order
	 */
	private static List<String> startOrder(Configuration configuration, Set<String> names)
	{
		Map<String, Set<String>> pending = new HashMap<>();
		for( String name : names )
		{
			Set<String> requires = new HashSet<>();
			ModuleDescriptor descriptor = configuration.findModule(name).get().reference().descriptor();
			for( ModuleDescriptor.Requires r : descriptor.requires() )
				if( names.contains(r.name()) ) requires.add(r.name());
			pending.put(name, requires);
		}
		
		List<String> order = new ArrayList<>();
		TreeSet<String> ready = new TreeSet<>();
		for( String name : names )
			if( pending.get(name).isEmpty() ) ready.add(name);
		
		// the module system refuses cyclic requires, so every module is eventually ready
		while( !ready.isEmpty() )
		{
			String next = ready.pollFirst();
			order.add(next);
			for( String name : names )
				if( pending.get(name).remove(next) && pending.get(name).isEmpty() ) ready.add(name);
		}
		return order;
	}
	
	/**
	 * Returns the module layer in which all plugins are loaded
	 * @return the module layer in which all plugins are loaded
	 */
	public static ModuleLayer getModuleLayer() { return pluginLayer; }
	
	/**
	 * Returns the list of all loaded plugins
	 * @return the list of all loaded plugins
	 */
	public static List<Plugin> all()
	{
		return Collections.unmodifiableList(plugins);
	}

	/**
	 * Returns the class loader of the module that holds the specified class, among the plugin layer and the boot module.
	 * <p>The module is found by the package of the class, which belongs to exactly one module. For plugin modules,
	 * the class must also exist in the module, so that a name that does not exist is never handed to any class loader.
	 * For the other modules, the class loader of the module decides.</p>
	 * @param className the binary name of the class
	 * @return the class loader of the module holding the class, or null if no module can hold it
	 */
	public static ClassLoader loaderOf(String className)
	{
		Module m = owner(className);
		if( m == null ) return null;

		Set<String> entries = classes.get(m.getName());
		if( entries != null && !entries.contains(className.replace('.', '/') + ".class") ) return null;

		return m.getClassLoader();
	}

	/**
	 * Returns the class entries of the specified plugin module, as their path in the jar ("a/b/C.class").
	 * @param moduleName the module name
	 * @return the class entries of the module, or null if it is not a plugin module
	 */
	public static Set<String> classes(String moduleName)
	{
		return classes.get(moduleName);
	}

	/**
	 * Returns the module that holds the package of the specified class.
	 * @param className the binary name of the class
	 * @return the module that holds the package of the class, or null if there is none
	 */
	private static Module owner(String className)
	{
		int dot = className.lastIndexOf('.');
		if( dot < 0 ) return null;
		return packages.get(className.substring(0, dot));
	}

	/**
	 * Indexes the packages of every module in the plugin layer, and the classes of the plugin modules.
	 * The boot module is indexed as a plugin since it provides {@link Boot#INSTANCE}.
	 * @param configuration the plugin layer configuration
	 */
	private static void index(Configuration configuration)
	{
		Map<String, Module> p = new HashMap<>();
		Map<String, Set<String>> c = new HashMap<>();

		for( Module m : pluginLayer.modules() )
		{
			for( String pkg : m.getPackages() )
				p.put(pkg, m);

			boolean isPlugin = m.getDescriptor().provides().stream().anyMatch(s -> s.service().equals(Plugin.class.getName()));
			if( isPlugin )
				c.put(m.getName(), list(configuration.findModule(m.getName()).get().reference()));
		}

		Module boot = Plugin.class.getModule();
		if( boot.isNamed() )
		{
			for( String pkg : boot.getPackages() )
				p.put(pkg, boot);
			c.put(boot.getName(), list(ModuleLayer.boot().configuration().findModule(boot.getName()).get().reference()));
		}

		packages = p;
		classes = c;
	}

	/**
	 * Lists the class entries of a module
	 * @param reference the module reference
	 * @return the class entries, excluding the module descriptor and the versioned entries of multi-release jars
	 * @throws UncheckedIOException if the module content cannot be read
	 */
	private static Set<String> list(ModuleReference reference)
	{
		try( ModuleReader reader = reference.open() )
		{
			return reader.list()
				.filter(e -> e.endsWith(".class") && !e.equals("module-info.class") && !e.startsWith("META-INF/"))
				.collect(Collectors.toUnmodifiableSet());
		}
		catch(IOException e)
		{
			throw new UncheckedIOException("Cannot list the classes of module " + reference.descriptor().name(), e);
		}
	}

	/**
	 * Enable Module JNI.
	 * This method is only available since Java 22 so use reflection to ensure compatibility with previous releases.
	 * @param c the module controller
	 * @param m the module
	 */
	private static void enableNativeAccess(Controller c, Module m)
	{
		try { c.getClass().getMethod("enableNativeAccess", Module.class).invoke(c, m); }
		catch (Exception e) { /* ignore */ }
	}
	
	// =========================================
	//
	// PLUGIN CLASS LOADER
	//
	// =========================================
	
	/**
	 * This custom ClassLoader will lookup "shared" classes in modules that are not recognized as a Plugin.
	 * Plugins reach each other through their module 'requires' only.
	 */
	private static class SharedPluginClassLoader extends ClassLoader
	{
		public SharedPluginClassLoader()
		{
			super(Plugin.class.getClassLoader());
		}

		@Override
		protected Class<?> findClass(String name) throws ClassNotFoundException
		{
			// only the owner of the package is asked: a module loader asked for a class of another package
			// hands it back to this loader, and two threads doing so in opposite order deadlock
			Module m = owner(name);
			if( m == null || classes.containsKey(m.getName()) )
				throw new ClassNotFoundException(name);
			return m.getClassLoader().loadClass(name);
		}
	}
}
