module aeonics.boot
{
	requires jdk.management;
	
	exports aeonics;
	
	uses aeonics.Plugin;
	
	/** 
	 * Starting at Java 21, not all standard modules are
	 * loaded at boot time to reduce memory footprint. 
	 * 
	 * There is no possibility to import them afterwards.
	 * 
	 * So either (a) we force the boot to load selected modules
	 * by adding a 'requires' directive here, or (b) we launch
	 * the application with a command line '--add-modules'.
	 */
	requires java.sql;
	requires java.sql.rowset;
}
