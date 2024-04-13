package aeonics.manager;

import java.util.Map;
import java.util.function.Consumer;

import aeonics.data.Data;
import aeonics.entity.Entity;
import aeonics.template.Parameter;
import aeonics.util.StringUtils;
import aeonics.util.Tuple;

/**
 * Manages common configuration parameters for all entity instances.
 * The configuration parameters are typically grouped by entity type.
 * Entities have the possibility to {@link #watch(String, String, Consumer)} a specified value and
 * be notified when the value changes.
 */
public abstract class Config extends Manager.Type
{
	/**
	 * Declares a new common configuration parameter for the target entity type
	 * @param type the entity type (should be or will be converted to lower case).
	 * @param parameter the parameter definition
	 */
	public abstract void declare(String type, Parameter parameter);
	
	/**
	 * Declares a new common configuration parameter for the target entity type
	 * @param type the entity type
	 * @param parameter the parameter definition
	 */
	public void declare(Class<?> type, Parameter parameter)
	{
		declare(StringUtils.toLowerCase(type), parameter);
	}
	
	/**
	 * Fetches the configuration parameter value for the specified entity type and parameter name.
	 * @param type the entity type (should be or will be converted to lower case)
	 * @param name the name of the configuration parameter
	 * @return the configuration parameter value
	 */
	public abstract Data get(String type, String name);
	
	/**
	 * Fetches the configuration parameter value for the specified entity type and parameter name.
	 * @param type the entity type
	 * @param name the name of the configuration parameter
	 * @return the configuration parameter value
	 */
	public Data get(Class<?> type, String name)
	{
		return get(StringUtils.toLowerCase(type), name);
	}
	
	/**
	 * Fetches the configuration parameter value for the specified entity type and parameter name.
	 * @param entity the entity instance. Its {@link Entity#type()} method will be used.
	 * @param name the name of the configuration parameter
	 * @return the configuration parameter value
	 */
	public Data get(Entity entity, String name)
	{
		return get(entity.type(), name);
	}
	
	/**
	 * Fetches the configuration parameter value for the specified concatenated key.
	 * The key will be split by '_' or '.' and converted to lower case: <code>Entity.Type.NAME</code> will be converted to the configuration 
	 * parameter <code>entity type &gt; name</code>
	 * @param key the parameter name with at least two components separated by a '.' or a '_'
	 * @return the configuration parameter value or null if the key is invalid
	 */
	public Data get(String key)
	{
		if( key == null || key.isBlank() ) return null;
		
		String[] parts = StringUtils.trim(key, '_', '.').split("[_.]", 2);
		if( parts.length < 2 ) return null;
		
		return get(parts[0], parts[1]);
	}
	
	/**
	 * Checks if the configuration parameter value for the specified entity type and parameter name is set.
	 * @param type the entity type (should be or will be converted to lower case)
	 * @param name the name of the configuration parameter
	 * @return true if the configuration parameter is set, regardless of its value
	 */
	public abstract boolean contains(String type, String name);
	
	/**
	 * Checks if the configuration parameter value for the specified entity type and parameter name is set.
	 * @param type the entity type
	 * @param name the name of the configuration parameter
	 * @return true if the configuration parameter is set, regardless of its value
	 */
	public boolean contains(Class<?> type, String name)
	{
		return contains(StringUtils.toLowerCase(type), name);
	}
	
	/**
	 * Checks if the configuration parameter value for the specified entity type and parameter name is set.
	 * @param entity the entity instance. Its {@link Entity#type()} method will be used.
	 * @param name the name of the configuration parameter
	 * @return true if the configuration parameter is set, regardless of its value
	 */
	public boolean contains(Entity entity, String name)
	{
		return contains(entity.type(), name);
	}
	
	/**
	 * Checks if the configuration parameter value for the specified concatenated key is set.
	 * The key will be split by '_' or '.' and converted to lower case: <code>Entity.Type.NAME</code> will be converted to the configuration 
	 * parameter <code>entity type &gt; name</code>
	 * @param key the parameter name with at least two components separated by a '.' or a '_'
	 * @return true if the configuration parameter is set, regardless of its value
	 */
	public boolean contains(String key)
	{
		if( key == null || key.isBlank() ) return false;
		
		String[] parts = StringUtils.trim(key, '_', '.').split("[_.]", 2);
		if( parts.length < 2 ) return false;
		
		return contains(parts[0], parts[1]);
	}
	
	/**
	 * Sets the value of the specified configuration parameter. 
	 * @param type the entity type (should be or will be converted to lower case)
	 * @param name the name of the configuration parameter (should be or will be converted to lower case)
	 * @param value the new parameter value
	 * @return the previous value associated with that parameter if any
	 * @throws IllegalArgumentException if the value does not match the parameter requirements
	 */
	public abstract Data set(String type, String name, Data value);
	
	/**
	 * Sets the value of the specified configuration parameter. 
	 * @param type the entity type
	 * @param name the name of the configuration parameter (should be or will be converted to lower case)
	 * @param value the new parameter value
	 * @return the previous value associated with that parameter if any
	 * @throws IllegalArgumentException if the value does not match the parameter requirements
	 */
	public Data set(Class<?> type, String name, Data value)
	{
		return set(StringUtils.toLowerCase(type), name, value);
	}
	
	/**
	 * Sets the value of the specified configuration parameter. 
	 * @param entity the entity instance. Its {@link Entity#type()} method will be used.
	 * @param name the name of the configuration parameter (should be or will be converted to lower case)
	 * @param value the new parameter value
	 * @return the previous value associated with that parameter if any
	 * @throws IllegalArgumentException if the value does not match the parameter requirements
	 */
	public Data set(Entity entity, String name, Data value)
	{
		return set(entity.type(), name, value);
	}
	
	/**
	 * Sets the value of the specified concatenated configuration parameter.
	 * The key will be split by '_' or '.' and converted to lower case: <code>Entity.Type.NAME</code> will be converted 
	 * to the configuration parameter <code>entity type &gt; name</code>
	 * @param key the parameter name with at least two components separated by a '.' or a '_'
	 * @param value the new parameter value
	 * @return the previous value associated with that parameter if any, or null if the key is invalid
	 */
	public Data set(String key, Data value)
	{
		if( key == null || key.isBlank() ) return null;
		
		String[] parts = StringUtils.trim(key, '_', '.').split("[_.]", 2);
		if( parts.length < 2 ) return null;
		
		return set(parts[0], parts[1], value);
	}
	
	/**
	 * Removes the value of the specified configuration parameter. 
	 * @param type the entity type (should be or will be converted to lower case)
	 * @param name the name of the configuration parameter (should be or will be converted to lower case)
	 * @return the previous value associated with that parameter if any
	 */
	public abstract Data remove(String type, String name);
	
	/**
	 * Removes the value of the specified configuration parameter. 
	 * @param type the entity type
	 * @param name the name of the configuration parameter (should be or will be converted to lower case)
	 * @return the previous value associated with that parameter if any
	 */
	public Data remove(Class<?> type, String name)
	{
		return remove(StringUtils.toLowerCase(type), name);
	}
	
	/**
	 * Removes the value of the specified configuration parameter. 
	 * @param entity the entity instance. Its {@link Entity#type()} method will be used.
	 * @param name the name of the configuration parameter (should be or will be converted to lower case)
	 * @return the previous value associated with that parameter if any
	 */
	public Data remove(Entity entity, String name)
	{
		return remove(entity.type(), name);
	}
	
	/**
	 * Removes the value of the specified concatenated configuration parameter.
	 * The key will be split by '_' or '.' and converted to lower case: <code>Entity.Type.NAME</code> will be converted 
	 * to the configuration parameter <code>entity type &gt; name</code>
	 * @param key the parameter name with at least two components separated by a '.' or a '_'
	 * @return the previous value associated with that parameter if any
	 */
	public Data remove(String key)
	{
		if( key == null || key.isBlank() ) return null;
		
		String[] parts = StringUtils.trim(key, '_', '.').split("[_.]", 2);
		if( parts.length < 2 ) return null;
		
		return remove(parts[0], parts[1]);
	}
	
	/**
	 * Adds a callback that will be triggered when the config value changes.
	 * The key will be split by '_' or '.' and converted to lower case: <code>Entity.Type.NAME</code> will be converted 
	 * to the configuration parameter <code>entity type &gt; name</code>
	 * @param key the parameter name with at least two components separated by a '.' or a '_'
	 * @param callback the callback function, it will receive a {@link Tuple} with the full config key and the value
	 */
	public void watch(String key, Consumer<Tuple<String, Data>> callback)
	{
		if( key == null || key.isBlank() ) return;
		
		String[] parts = StringUtils.trim(key, '_', '.').split("[_.]", 2);
		if( parts.length < 2 ) return;
		
		watch(parts[0], parts[1], callback);
	}
	
	/**
	 * Adds a callback that will be triggered when the config value changes.
	 * @param type the entity type
	 * @param name the name of the configuration parameter (should be or will be converted to lower case)
	 * @param callback the callback function, it will receive a {@link Tuple} with the full config key and the value
	 */
	public void watch(Class<?> type, String name, Consumer<Tuple<String, Data>> callback)
	{
		watch(StringUtils.toLowerCase(type), name, callback);
	}
	
	/**
	 * Adds a callback that will be triggered when the config value changes.
	 * @param entity the entity instance. Its {@link Entity#type()} method will be used.
	 * @param name the name of the configuration parameter (should be or will be converted to lower case)
	 * @param callback the callback function, it will receive a {@link Tuple} with the full config key and the value
	 */
	public void watch(Entity entity, String name, Consumer<Tuple<String, Data>> callback)
	{
		watch(entity.type(), name, callback);
	}
	
	/**
	 * Adds a callback that will be triggered when the config value changes.
	 * @param type the entity type
	 * @param name the name of the configuration parameter (should be or will be converted to lower case)
	 * @param callback the callback function, it will receive a {@link Tuple} with the full config key and the value
	 */
	public abstract void watch(String type, String name, Consumer<Tuple<String, Data>> callback);
	
	/**
	 * Returns all the values for all the parameters of the given entity type.
	 * @param type the entity type (should be or will be converted to lower case)
	 * @return all matching parameters and their value
	 */
	public abstract Map<String, Data> all(String type);
	
	/**
	 * Returns all the values for all the parameters of the given entity type.
	 * @param type the entity type
	 * @return all matching parameters and their value
	 */
	public Map<String, Data> all(Class<?> type)
	{
		return all(StringUtils.toLowerCase(type));
	}
	
	/**
	 * Returns all the values for all the parameters of the given entity type.
	 * @param entity the entity instance. Its {@link Entity#type()} method will be used.
	 * @return all matching parameters and their value
	 */
	public Map<String, Data> all(Entity entity)
	{
		return all(entity.type());
	}
	
	/**
	 * Hardcoded value of the manager type to the {@link Config} class
	 */
	public final String type() { return StringUtils.toLowerCase(Config.class); }
}
