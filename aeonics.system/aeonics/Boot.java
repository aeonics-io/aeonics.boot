package aeonics;

import java.lang.management.ManagementFactory;
import java.net.URL;

import aeonics.manager.Lifecycle;
import aeonics.manager.Logger;
import aeonics.manager.Manager;
import aeonics.util.Protocols;

/**
 * This is the main entry point of the system
 */
public class Boot 
{
	/** 
	 * This is the first static initialization time in ms.
	 * It means that the JVM has booted and loaded the {@link Boot} class.
	 */
	public static final long START_TIME = System.currentTimeMillis();
	
	/** 
	 * This is the JVM start time in ms.
	 */
	public static final long BOOT_TIME = ManagementFactory.getRuntimeMXBean().getStartTime();
	
	/** 
	 * This is the current version of the system.
	 */
	public static final String VERSION = "0.1-alpha";
	
	/** 
	 * This is the main thread of the application.
	 */
	public static final Thread MAIN = Thread.currentThread();
	
	/**
	 * These are the author credits. This must remain untouched and appear at application start.
	 */
	public static final String CREDITS = 
	      "\n\n"
		+ "       d8888 8888888888 .d88888b.  888b    888 8888888 .d8888b.   .d8888b.  \n"
	    + "      d88888 888       d88P\" \"Y88b 8888b   888   888  d88P  Y88b d88P  Y88b \n"
	    + "     d88P888 888       888     888 88888b  888   888  888    888 Y88b.      \n"
	    + "    d88P 888 8888888   888     888 888Y88b 888   888  888         \"Y888b.   \n"
	    + "   d88P  888 888       888     888 888 Y88b888   888  888            \"Y88b. \n"
	    + "  d88P   888 888       888     888 888  Y88888   888  888    888       \"888 \n"
	    + " d8888888888 888       Y88b. .d88P 888   Y8888   888  Y88b  d88P Y88b  d88P \n"
	    + "d88P     888 8888888888 \"Y88888P\"  888    Y888 8888888 \"Y8888P\"   \"Y8888P\"  \n"
	  + "\n";
	
	/**
	 * This is the main entry point of the system
	 * @param args command line arguments
	 */
	public static void main(String[] args)
	{
		System.out.println(CREDITS);
		
		try
		{
			if( args.length > 0 && (args[0].equals("-h") || args[0].equals("--help") || args[0].equals("-?")) )
			{
				System.out.println("Aeonics version " + VERSION +
					"\n Usage with system properties:" +
					"\n -DAEONICS_MANAGER_LOGGER_LEVEL=   The log level of the system" +
					"\n -DAEONICS_PLUGIN_LOADER_PATH=     The plugin folder path" +
					"\n" +
					"\nUsage with environment variables:" + 
					"\n AEONICS_MANAGER_LOGGER_LEVEL      The log level of the system" +
					"\n AEONICS_PLUGIN_LOADER_PATH        The plugin folder path" +
					"\n" +
					"\nDefaults:" + 
					"\n AEONICS_MANAGER_LOGGER_LEVEL:     700" +
					"\n AEONICS_PLUGIN_LOADER_PATH:       plugins" +
					"\n" + 
					"Other specific properties may be required for some other plugins or managers");
				return;
			}
			
			// we should set this first because it is static-final used in sun.*
			System.setProperty("jdk.tls.ephemeralDHKeySize", "2048");
			
			// there can only be one stream handler factory
			URL.setURLStreamHandlerFactory(new Protocols());
			
			Logger.CONSOLE.info(Boot.class, "Aeonics {} starting.", Boot.VERSION);
			start();
			Logger.CONSOLE.info(Boot.class, "Complete.");
		}
		catch(Throwable e)
		{
			while( e.getCause() != null ) e = e.getCause();
			e.printStackTrace(System.err);
			System.exit(1);
		}
	}
	
	private static void start()
	{
		// =============================
		// TEMPORARY CONSOLE LOGGER
		// =============================
		
		String level = System.getProperty("AEONICS_MANAGER_LOGGER_LEVEL");
		if( level == null || level.isBlank() ) level = System.getenv("AEONICS_MANAGER_LOGGER_LEVEL");
		try { Integer.parseInt(level); } catch(Exception e) { level = "700"; }
		int initialLevel = Integer.parseInt(level);
		System.setProperty("AEONICS_MANAGER_LOGGER_LEVEL", ""+initialLevel);

		Logger.CONSOLE.level(initialLevel);
		Manager.set(Logger.class, Logger.CONSOLE);
		
		// =============================
		// LOAD PLUGINS
		// =============================
		
		Plugin.Loader.load();
		
		// =============================
		// LIFECYCLE BOOT
		// =============================
		
		Lifecycle lifecycle = Manager.of(Lifecycle.class);
		if( lifecycle == null )
		{
			Manager.of(Logger.class).severe(Lifecycle.class, "Missing required implementation");
			return;
		}
		lifecycle.boot();
		
		// when the lifecycle.boot() returns, it means we are shutting down
	}
}
