package aeonics.manager;

import aeonics.data.Data;
import aeonics.util.StringUtils;

/**
 * The Vault is meant to store sensitive information in a secure manner, typically encrypted.
 * It is possible to store and retrieve data with a (possibly empty) symmetric key.
 * 
 * <p>In order to be encrypted and decrypted, the {@link Data#asString()} form will be used. Therefore, it is important to use flat string data.</p>
 * 
 * <p>It is recommended but not mandatory that implementations rely on {@link Security#encrypt(String, String)} to encrypt the values.</p>
 */
public abstract class Vault extends Manager.Type
{
	/**
	 * Returns the data associated with the specified name.
	 * This is the same as calling {@link #get(String, String)} with a <code>null</code> key.
	 * @param name the value to retrieve 
	 * @return the secured data or null if there is no data associated with that name
	 * @throws SecurityException if the value requires a non null key or if any other underlying security exception happens
	 */
	public Data get(String name) throws SecurityException { return get(name, null); }
	
	/**
	 * Returns the data associated with the specified name.
	 * The value is returned if the key matches.
	 * @param name the value to retrieve 
	 * @param key the key
	 * @return the secured data or null if there is no data associated with that name
	 * @throws SecurityException if the key does not match or if any other underlying security exception happens
	 */
	public abstract Data get(String name, String key) throws SecurityException;
	
	/**
	 * Stores the value securely but not enforced by a specific key.
	 * This is the same as calling {@link #set(String, Data, String)} with a <code>null</code> key.
	 * @param name the value name
	 * @param value the value data, it will be transformed {@link Data#asString()} in order to be encrypted
	 * @throws SecurityException if you try to override an existing value with a non-null key or if any other underlying security exception happens
	 */
	public void set(String name, Data value) throws SecurityException { set(name, value, null); }
	
	/**
	 * Stores the value securely and enforced by a specific key (unless null).
	 * @param name the value name
	 * @param value the value data, it will be transformed {@link Data#asString()} in order to be encrypted
	 * @param key the key
	 * @throws SecurityException if you try to override an existing value with a different key or if any other underlying security exception happens
	 */
	public abstract void set(String name, Data value, String key) throws SecurityException;
	
	/**
	 * Removes the data associated with the specified name.
	 * This is the same as calling {@link #remove(String, String)} with a <code>null</code> key.
	 * @param name the value to retrieve 
	 * @throws SecurityException if the value requires a non null key or if any other underlying security exception happens
	 */
	public void remove(String name) throws SecurityException { remove(name, null); }
	
	/**
	 * Removes the data associated with the specified name.
	 * The value can be removed if the key matches.
	 * @param name the value to retrieve 
	 * @param key the key
	 * @throws SecurityException if the key does not match or if any other underlying security exception happens
	 */
	public abstract void remove(String name, String key) throws SecurityException;
	
	/**
	 * Hardcoded value of the manager type to the {@link Vault} class
	 */
	public final String type() { return StringUtils.toLowerCase(Vault.class); }
}
