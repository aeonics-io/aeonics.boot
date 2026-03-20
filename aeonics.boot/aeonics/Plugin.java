package aeonics;

import java.lang.ModuleLayer.Controller;
import java.lang.module.Configuration;
import java.lang.module.ModuleDescriptor;
import java.lang.module.ModuleFinder;
import java.lang.module.ModuleReference;
import java.nio.file.Paths;
import java.util.Collections;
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
	 * This method will be called by the lifecycle manager after all required dependencies
	 * are met. You should register your callback functions for other lifecycle events in this
	 * method.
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
	
	/**
	 * Initializes the plugin loading mechanism.
	 */
	public static void initialize()
	{
		if( !initialized.compareAndSet(false, true) ) return;
		
		String path = System.getProperty("AEONICS_PLUGIN_PATH");
		if( path == null || path.isBlank() ) path = System.getenv("AEONICS_PLUGIN_PATH");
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
		
		plugins = ServiceLoader
	        .load(pluginLayer, Plugin.class)
	        .stream()
	        .map(Provider::get)
	        .collect(Collectors.toList());
		
		plugins
			.forEach(p -> { try { p.start(); } catch(Exception e) { e.printStackTrace(); } });
		
		// add the boot plugin to the list
		plugins.add(Boot.INSTANCE);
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
	 */
	private static class SharedPluginClassLoader extends ClassLoader
	{
		public SharedPluginClassLoader()
		{
			super(Plugin.class.getClassLoader());
		}
		
		private ThreadLocal<String> itself = new ThreadLocal<String>();
		
		@Override
		protected Class<?> findClass(String name) throws ClassNotFoundException 
		{
			try { return super.findClass(name); }
			catch(ClassNotFoundException e)
			{
				if( name.equals(itself.get()) )
					throw e;
				
				for( Module m : getModuleLayer().modules() )
				{
					boolean isPlugin = false;
					for( Plugin p : plugins )
					{
						if( p.name().equals(m.getName()) )
						{
							isPlugin = true;
							break;
						}
					}
					
					if( !isPlugin )
					{
						try
						{
							itself.set(name);
							return m.getClassLoader().loadClass(name);
						}
						catch(ClassNotFoundException x) { /* ignore */ }
						finally { itself.remove(); }
					}
				}
				throw e;
			}
		}
	}
}
