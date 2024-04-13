module aeonics.system
{
	requires java.compiler;
	requires jdk.management;
	requires java.sql;
	
	exports aeonics;
	exports aeonics.data;
	exports aeonics.entity;
	exports aeonics.entity.security;
	exports aeonics.manager;
	exports aeonics.template;
	exports aeonics.util;
	
	uses aeonics.Plugin;
}
