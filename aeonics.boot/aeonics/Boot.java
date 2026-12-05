package aeonics;

import java.io.PrintStream;
import java.lang.management.ManagementFactory;
import java.net.URL;
import java.util.concurrent.atomic.AtomicReference;

/**
 * This is the main entry point of the system
 */
public class Boot extends Plugin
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
	public static final String VERSION = "1.0";
	
	/** 
	 * This is the main thread of the application.
	 */
	public static final Thread MAIN = Thread.currentThread();
	
	/** 
	 * This is the boot plugin instance.
	 */
	public static final Boot INSTANCE = new Boot();
	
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
		if( args.length > 0 && (args[0].equals("-h") || args[0].equals("--help") || args[0].equals("-?")) )
		{
			System.out.println("Aeonics version " + VERSION +
				"\n Usage with system properties:" +
				"\n -DAEONICS_MANAGER_LOGGER__LEVEL=   The log level of the system" +
				"\n -DAEONICS_PLUGIN__PATH=            The plugin folder path" +
				"\n" +
				"\nUsage with environment variables:" + 
				"\n AEONICS_MANAGER_LOGGER__LEVEL      The log level of the system" +
				"\n AEONICS_PLUGIN__PATH               The plugin folder path" +
				"\n" +
				"\nDefaults:" + 
				"\n AEONICS_MANAGER_LOGGER__LEVEL:     700" +
				"\n AEONICS_PLUGIN__PATH:              plugins" +
				"\n" + 
				"Other specific properties may be required for some other plugins or managers");
			return;
		}
		else
			INSTANCE.start();
	}
	
	/**
	 * System igniter to start the application.
	 */
	private final static AtomicReference<Runnable> spark = new AtomicReference<Runnable>(null);
	
	/**
	 * Sets the system spark function to trigger the application start once all plugins are loaed.
	 * <p>First come, first served. Only one spark function is allowed.</p>
	 * <p>When the spark function returns, the system shuts down.</p>
	 * @param value the system spark function
	 */
	public static void spark(Runnable value)
	{
		spark.compareAndSet(null, value);
	}
	
	public String summary() { return "System boot plugin " + VERSION; }
	public String description() { return "This minimal boot plugin is responsible to start the system and load the plugins."; }
	protected void start()
	{
		// in case System.out is replaced
		PrintStream out = System.out;
		out.println(CREDITS);
		
		try
		{
			// we should set this first because it is static-final used in sun.*
			System.setProperty("jdk.tls.ephemeralDHKeySize", "2048");
			
			// there can only be one stream handler factory
			URL.setURLStreamHandlerFactory(new Protocols());
			
			out.println("{\"date\": " + System.currentTimeMillis() + ", \"level\": 800, \"type\": \"aeonics.Boot\", \"message\": \"Aeonics " + Boot.VERSION + " starting.\"}");
			
			Plugin.initialize();
			Runnable r = spark.get();
			if( r != null ) r.run();
			
			out.println("{\"date\": " + System.currentTimeMillis() + ", \"level\": 800, \"type\": \"aeonics.Boot\", \"message\": \"Complete.\"}");
		}
		catch(Throwable e)
		{
			// the whole cause chain: the JDK prints each cause once, even in a chain that loops
			e.printStackTrace(out);
			System.exit(1);
		}
	}
}
