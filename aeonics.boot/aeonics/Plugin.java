package aeonics;

import java.lang.module.Configuration;
import java.lang.module.ModuleDescriptor;
import java.lang.module.ModuleFinder;
import java.lang.module.ModuleReference;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.ServiceLoader;
import java.util.ServiceLoader.Provider;
import java.util.Set;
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
 *     requires aeonics.system;
 *     provides aeonics.Plugin with my.MyPlugin;
 * }</pre>
 * 
 * <p>In order for the plugin lifecycle to proceed properly, it is important that nothing happens in the constructor.
 * The {@link #start()} method will be called when all plugins are preloaded in the system.</p>
 * 
 * <p>Example plugin implementation:</p>
 * <pre>public class MyPlugin {
 *     public void start() {
 *         Manager.of(Lifecycle.class).on(Lifecycle.Phase.LOAD, Callback.once(() -&gt; {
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
	abstract public String summary();
	
	/**
	 * Returns this plugin description.
	 * @return the plugin description
	 */
	abstract public String description();
	
	/**
	 * This method will be called by the lifecycle manager after all required dependencies
	 * are met. You should register your callback functions for other lifecycle events in this
	 * method.
	 */
	public abstract void start();
	
	// =========================================
	//
	// PLUGIN LOADER
	//
	// =========================================
	
	private static Set<String> plugins = new HashSet<>();
	private static ModuleLayer pluginLayer = null;
	private static AtomicBoolean initialized = new AtomicBoolean(false);
	
	/**
	 * Initializes the plugin loading mechanism.
	 */
	public static void initialize()
	{
		if( !initialized.compareAndSet(false, true) ) return;
		
		String path = System.getProperty("AEONICS_PLUGIN_LOADER_PATH");
		if( path == null || path.isBlank() ) path = System.getenv("AEONICS_PLUGIN_LOADER_PATH");
		if( path == null || path.isBlank() ) path = "plugins";
		
		ModuleFinder pluginsFinder = ModuleFinder.of(Paths.get(path));
		
		List<String> pluginNames = pluginsFinder
	        .findAll()
	        .stream()
	        .map(ModuleReference::descriptor)
	        .map(ModuleDescriptor::name)
	        .collect(Collectors.toList());

		Configuration pluginsConfiguration = ModuleLayer
	        .boot()
	        .configuration()
	        .resolve(pluginsFinder, ModuleFinder.of(), pluginNames);

		pluginLayer = ModuleLayer
			.boot()
			.defineModulesWithManyLoaders(pluginsConfiguration, Plugin.class.getClassLoader());

		List<Plugin> services = ServiceLoader
	        .load(pluginLayer, Plugin.class)
	        .stream()
	        .map(Provider::get)
	        .collect(Collectors.toList());
		
		services
			.stream()
			.peek(p -> plugins.add(p.getClass().getModule().getName()))
			.forEach(p -> { try { p.start(); } catch(Exception e) { e.printStackTrace(); } });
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
	public static Set<String> all()
	{
		return Collections.unmodifiableSet(plugins);
	}
}
