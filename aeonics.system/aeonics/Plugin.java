package aeonics;

import java.io.IOException;
import java.io.InputStream;
import java.lang.module.Configuration;
import java.lang.module.ModuleDescriptor;
import java.lang.module.ModuleFinder;
import java.lang.module.ModuleReader;
import java.lang.module.ModuleReference;
import java.lang.module.ModuleDescriptor.Modifier;
import java.lang.module.ModuleDescriptor.Provides;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import aeonics.manager.Lifecycle;
import aeonics.manager.Logger;
import aeonics.manager.Manager;
import aeonics.util.Documented;
import aeonics.util.Internal;
import aeonics.util.Protocols;

/**
 * This class serves as a service provider for the system extension plugins.
 * Implementations of this class are intended to be used as service providers in the
 * context of the Java module system's 'uses' directive.
 *
 * <p>Plugins wishing to provide an implementation of this service should declare it
 * using 'provides' directive in their module-info.java file and provide a parameterless constructor.</p>
 * 
 * <p><b>Note:</b> only one Plugin is supported by java module</p>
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
 * The {@link #start()} method will be called when all plugins are preloaded by the system.</p>
 * 
 * <p>Example plugin implementation:</p>
 * <pre>public class MyPlugin {
 *     public void start() {
 *         Manager.of(Lifecycle.class).on(Lifecycle.Phase.LOAD, Callback.once(() -&gt; {
 *             ...
 *         }));
 *     }
 * }</pre>
 * @see Lifecycle
 */
public abstract class Plugin implements Documented
{
	/**
	 * Returns this plugin name.
	 * The plugin name is equal to the name of the java module that provides it.
	 * @return the plugin name
	 */
	public final String name() { return this.getClass().getModule().getName(); }
	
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
	
	/**
	 * Returns the list of all loaded plugins
	 * @return the list of all loaded plugins
	 */
	public static Set<String> all() { return Collections.unmodifiableSet(Loader.finder.plugins.keySet()); }
	
	/**
	 * Plugin loader facility
	 */
	@Internal
	static class Loader
	{
		private static AtomicBoolean loaded = new AtomicBoolean(false);
		
		/**
		 * Initiates the plugin loading procedure.
		 * @throws IllegalStateException if this method is called more than once
		 */
		static void load()
		{
			if( !loaded.compareAndSet(false, true) )
				throw new IllegalStateException("Plugin load procedure has already started");
			
			String path = System.getProperty("AEONICS_PLUGIN_LOADER_PATH");
			if( path == null || path.isBlank() ) path = System.getenv("AEONICS_PLUGIN_LOADER_PATH");
			if( path == null || path.isBlank() ) path = "plugins";
			
			try
			{
				Protocols.register("plugin", new PluginStreamHandler());
				
				finder = new PluginFinder(path);
				Configuration c = ModuleLayer.boot().configuration().resolve(finder, ModuleFinder.of(), finder.modules());
				layer = ModuleLayer.boot().defineModulesWithManyLoaders(c, new PluginClassLoader());
				
				List<Plugin> plugins = new LinkedList<>();
				ServiceLoader.load(layer, Plugin.class).forEach((plugin) -> { plugins.add(plugin); });
				for( Plugin plugin : plugins )
				{
					Manager.of(Logger.class).fine(Plugin.class, "Plugin {} starting", plugin.name());
					long start = System.nanoTime();
					try
					{
						plugin.start();
						Manager.of(Logger.class).fine(Plugin.class, "Plugin {} started in {}ms", plugin.name(), (System.nanoTime() - start)/1_000_000);
					} 
					catch(Exception e) { Manager.of(Logger.class).warning(Plugin.class, e); }
				};
			}
			catch(Exception e)
			{
				Manager.of(Logger.class).severe(Plugin.class, e);
				return;
			}
		}
		
		private static ModuleLayer layer = null;
		
		private static PluginFinder finder = null;
		
		private static class PluginStreamHandler extends URLStreamHandler
		{
			protected URLConnection openConnection(URL u) throws IOException
			{
				return new URLConnection(u)
				{
					public void connect() throws IOException
					{
						if( u == null || !u.getProtocol().equals("plugin") )
							throw new IOException("Invalid protocol");
					}
				   
					public InputStream getInputStream() throws IOException
					{
						try
						{
							return finder.find(u.getHost()).get()
								.open()
								.open(u.getPath())
								.get();
						}
						catch(Exception e)
						{
							throw new IOException(e);
						}
					}
				};
			}
		}
		
		private static class PluginClassLoader extends ClassLoader
		{
			public PluginClassLoader()
			{
				super(Plugin.class.getClassLoader());
			}
		}
		
		private static class PluginFinder implements ModuleFinder
		{
			private Map<String, PluginReference> plugins = new HashMap<>();
			
			public PluginFinder(String path) throws IOException
			{
				Path pluginPath = Paths.get(path).normalize();
				if( !pluginPath.toFile().isDirectory() )
					throw new IOException("Invalid plugins directory " + path);
				
				try
				{
					Files.walkFileTree(pluginPath, new SimpleFileVisitor<Path>()
					{
						public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException
						{
							if( !attrs.isRegularFile() || !Files.isReadable(file) ) return FileVisitResult.CONTINUE;

							if( file.toString().endsWith(".jar") )
							{
								try
								{
									load(file.toString());
								}
								catch(Exception x)
								{
									Manager.of(Logger.class).warning(Plugin.class, x);
								}
							}
							
							return FileVisitResult.CONTINUE;
						}
					});
				}
				catch(Exception e)
				{
					Manager.of(Logger.class).severe(Plugin.class, e);
					return;
				}
			}
			
			private void load(String file) throws IOException
			{
				Manager.of(Logger.class).finer(Plugin.class, "Loading plugin {}", file);
				
				JarFile jarFile = new JarFile(file);
				JarEntry mi = jarFile.getJarEntry("module-info.class");
				ModuleDescriptor md = null;
				boolean hasPlugin = false;
				
				if( mi != null )
				{
					try( InputStream i = jarFile.getInputStream(mi) )
					{
						md = ModuleDescriptor.read(i);
						
						for( Provides p : md.provides() )
						{
							if( p.service().equals(Plugin.class.getCanonicalName()) )
							{
								if( hasPlugin )
								{
									Manager.of(Logger.class).warning(Plugin.class, "Unsupported duplicate plugin definition in {}", file);
									jarFile.close();
									return;
								}
								hasPlugin = true;
							}	
						}
					}
					catch(Throwable t)
					{
						jarFile.close();
						Manager.of(Logger.class).warning(Plugin.class, "Invalid module-info descriptor in {}", file);
						return;
					}
				}
				
				if( md == null )
					md = ModuleDescriptor.newModule(automaticModuleName(file), Set.of(Modifier.AUTOMATIC)).build();
				if( !hasPlugin )
					Manager.of(Logger.class).fine(Plugin.class, "Shared library {} loaded", md.name());
				
				
				if( plugins.containsKey(md.name()) )
				{
					jarFile.close();
					Manager.of(Logger.class).warning(Plugin.class, "Duplicate module definition for {}", md.name());
					return;
				}
				
				plugins.put(md.name(), new PluginReference(jarFile, md, URI.create("plugin://" + md.name())));
			}
			
			/**
			 * A JAR file that does not have a {@code module-info.class} in its
		     * top-level directory defines an <em>automatic module</em>, as follows:
		     * <ul>
		     *
		     *     <li><p> If the JAR file has the attribute "{@code Automatic-Module-Name}"
		     *     in its main manifest then its value is the {@linkplain
		     *     ModuleDescriptor#name() module name}. The module name is otherwise
		     *     derived from the name of the JAR file. </p></li>
		     *
		     *     <li><p> The {@link ModuleDescriptor#version() version}, and the
		     *     module name when the attribute "{@code Automatic-Module-Name}" is not
		     *     present, are derived from the file name of the JAR file as follows: </p>
		     *
		     *     <ul>
		     *
		     *         <li><p> The "{@code .jar}" suffix is removed. </p></li>
		     *
		     *         <li><p> If the name matches the regular expression {@code
		     *         "-(\\d+(\\.|$))"} then the module name will be derived from the
		     *         subsequence preceding the hyphen of the first occurrence. The
		     *         subsequence after the hyphen is parsed as a {@link
		     *         ModuleDescriptor.Version Version} and ignored if it cannot be
		     *         parsed as a {@code Version}. </p></li>
		     *
		     *         <li><p> All non-alphanumeric characters ({@code [^A-Za-z0-9]})
		     *         in the module name are replaced with a dot ({@code "."}), all
		     *         repeating dots are replaced with one dot, and all leading and
		     *         trailing dots are removed. </p></li>
		     *
		     *         <li><p> As an example, a JAR file named "{@code foo-bar.jar}" will
		     *         derive a module name "{@code foo.bar}" and no version. A JAR file
		     *         named "{@code foo-bar-1.2.3-SNAPSHOT.jar}" will derive a module
		     *         name "{@code foo.bar}" and "{@code 1.2.3-SNAPSHOT}" as the version.
		     *         </p></li>
		     *
		     *     </ul></li>
		     *
		     *     <li><p> The set of packages in the module is derived from the
		     *     non-directory entries in the JAR file that have names ending in
		     *     "{@code .class}". A candidate package name is derived from the name
		     *     using the characters up to, but not including, the last forward slash.
		     *     All remaining forward slashes are replaced with dot ({@code "."}). If
		     *     the resulting string is a legal package name then it is assumed to be
		     *     a package name. For example, if the JAR file contains the entry
		     *     "{@code p/q/Foo.class}" then the package name derived is
		     *     "{@code p.q}".</p></li>
		     *
		     *     <li><p> The contents of entries starting with {@code
		     *     META-INF/services/} are assumed to be service configuration files
		     *     (see {@link java.util.ServiceLoader}). If the name of a file
		     *     (that follows {@code META-INF/services/}) is a legal class name
		     *     then it is assumed to be the fully-qualified class name of a service
		     *     type. The entries in the file are assumed to be the fully-qualified
		     *     class names of provider classes. </p></li>
		     *
		     *     <li><p> If the JAR file has a {@code Main-Class} attribute in its
		     *     main manifest, its value is a legal class name, and its package is
		     *     in the set of packages derived for the module, then the value is the
		     *     module {@linkplain ModuleDescriptor#mainClass() main class}. </p></li>
		     *
		     * </ul>
			 * @see ModuleFinder#of(Path...)
			 * @param file the jar file name
			 * @return the automatic module name
			 */
			private String automaticModuleName(String file)
			{
				try 
				{
					return new JarFile(file).getManifest().getMainAttributes().getValue("Automatic-Module-Name");
				}
				catch(Exception e)
				{
					Manager.of(Logger.class).finest(Plugin.class, "No Automatic-Module-Name specified in {}", file);
				}
				
				String f = Paths.get(file).getFileName().toString();
				String name = f.substring(0, f.lastIndexOf("."));
				Matcher m = Pattern.compile("-(\\d+(\\.|$))").matcher(name);
				if( m.find() )
					name = name.substring(0, m.start());
				name = Pattern.compile("[^A-Za-z0-9]").matcher(name).replaceAll(".");
				name = Pattern.compile("(\\.)(\\1)+").matcher(name).replaceAll(".");
				name = Pattern.compile("^\\.").matcher(name).replaceAll("");
				name = Pattern.compile("\\.$").matcher(name).replaceAll("");
				
				return name;
			}
			
			public Optional<ModuleReference> find(String name) { return Optional.ofNullable(plugins.get(name)); }

			public Set<ModuleReference> findAll()
			{
				Set<ModuleReference> all = new HashSet<>();
				all.addAll(plugins.values());
				return all;
			}
			
			public Set<String> modules() { return plugins.keySet(); }
		}
		
		private static class PluginReference extends ModuleReference
		{
			private PluginReader reader = null;
			
			protected PluginReference(JarFile jarFile, ModuleDescriptor descriptor, URI location)
			{
				super(descriptor, location);
				reader = new PluginReader(jarFile, location);
			}

			public ModuleReader open() throws IOException { return reader; }
		}
		
		private static class PluginReader implements ModuleReader
		{
			private JarFile jarFile = null;
			private URI location = null;
			private List<String> entries = null;
			
			public PluginReader(JarFile jarFile, URI location)
			{
				this.jarFile = jarFile;
				this.location = location;
			}
			
			public Optional<InputStream> open(String name) throws IOException
			{
				JarEntry entry = jarFile.getJarEntry(name.startsWith("/") ? name.substring(1) : name);
				return Optional.ofNullable(
						entry == null ? 
						null : 
						jarFile.getInputStream(entry));
			}
			
			public Optional<URI> find(String name) throws IOException
			{
				return Optional.ofNullable(
					jarFile.getJarEntry(name.startsWith("/") ? name.substring(1) : name) == null ? 
					null : 
					location.resolve(name.startsWith("/") ? name : "/" + name));
			}

			public Stream<String> list() throws IOException
			{
				if( entries == null )
				{
					entries = jarFile.versionedStream()
	                    .map(JarEntry::getName)
	                    .collect(Collectors.toList());
				}
				
	            return entries.stream();
			}

			public void close() throws IOException
			{
				jarFile.close();
				jarFile = null;
				entries = null;
				location = null;
			}
		}
	}
}
