package aeonics.entity.security;

import java.util.function.Supplier;

import aeonics.data.Data;
import aeonics.entity.Entity;
import aeonics.entity.Registry;
import aeonics.manager.Manager;
import aeonics.manager.Security;
import aeonics.manager.Vault;
import aeonics.template.Item;
import aeonics.template.Parameter;
import aeonics.template.Template;
import aeonics.util.Json;
import aeonics.util.StringUtils;

/**
 * This item plays a role in the definition of the {@link Security}.
 * It represents a specific authentication provider that manages the login of users.
 * <p>Optionally, the identity provider may evaluate a specific security {@link Rule} 
 * using {@link Provider.Type#check(Rule.Type, User.Type, Data)}.</p>
 * <p>Each identity provider may also store private secure data about users if needed. 
 * That data is only accessible to the instance that stored it in the first place.</p>
 */
public abstract class Provider extends Item<Provider.Type>
{
	/**
	 * Superclass for all provider entities.
	 */
	public static abstract class Type extends Entity
	{
		/**
		 * private key to store private data
		 */
		private String key = null;
		
		/**
		 * Fetch private data related to the provided user.
		 * <p>If there is no data associated with this user, this method returns an empty data object.</p>
		 * @param user the target user
		 * @return the private data related to the provided user
		 */
		protected final Data privateData(User.Type user)
		{
			try
			{
				if( user == null ) return Data.map();
				Data data = Manager.of(Vault.class).get(Manager.of(Security.class).hash(id() + "." + user.id()), key);
				if( data.isEmpty() ) return data;
				return Json.decode(data.asString());
			}
			catch(Exception e)
			{
				return Data.map();
			}
		}
		
		/**
		 * Sets or removes private data related to the provided user.
		 * If the provided data is <code>null</code> then the private data is removed entirely.
		 * @param user the target user
		 * @param data the private data related to the provided user, or null to remove the related data
		 */
		protected final void privateData(User.Type user, Data data)
		{
			if( user == null ) throw new IllegalArgumentException("Invalid user");
			if( data != null && !data.isMap() ) throw new IllegalArgumentException("Invalid data");
			
			try
			{
				if( data == null ) Manager.of(Vault.class).remove(Manager.of(Security.class).hash(id() + "." + user.id()), key);
				else Manager.of(Vault.class).set(Manager.of(Security.class).hash(id() + "." + user.id()), data, key);
			}
			catch(Exception e)
			{
				throw new RuntimeException("Operation failed");
			}
		}
		
		/**
		 * Returns true if this provider supports authenticating the specified user login.
		 * <p>This method should be a quick indication and not an extensive check, so it may happen that this method returns true inadvertently.</p>
		 * @param user the user login
		 * @return true if this provider supports authenticating the specified user login
		 */
		public abstract boolean supports(String user);
		
		/**
		 * Authenticates a user based on the provided opaque credentials.
		 * @param context the authentication credentials
		 * @return the matching user instance or null if no user matches
		 */
		public abstract User.Type authenticate(Data context);
		
		/**
		 * Checks if the user passes the specified rule.
		 * <p>This method may be called by a specific {@link Rule} that wants the explicit decision from the providers
		 * (i.e. {@link Rule.AskProviders}).</p>
		 * @param rule the rule to evaluate, must not be null
		 * @param user the user, must not be null
		 * @param context the context data to check against matching policies, may be null
		 * @return true if the user is explicitly denied
		 */
		public boolean check(Rule.Type rule, User.Type user, Data context) { return true; }
		
		/**
		 * Returns true if this provider is active
		 * @return true if this provider is active
		 */
		public boolean active() { return valueOf("active").asBool(); }
		
		/**
		 * Hardcoded category to the {@link Provider} class
		 */
		public final String category() { return StringUtils.toLowerCase(Provider.class); }
		
		public Data export()
		{
			return super.export().put("__key", key);
		}
	}
	
	public Template<? extends Provider.Type> template()
	{
		return super.template()
			.add(new Parameter("active")
				.summary("Active")
				.description("Whether or not this provider is active")
				.defaultValue(Data.of(true)))
			.add(new Parameter("automatic")
				.summary("Automatic registration")
				.description("Whether or not this provider should automatically register with the user on first connection.")
				.defaultValue(Data.of(true)))
			.builder((data, instance) -> 
			{
				if( instance instanceof Provider.Type )
				{
					if( data.containsKey("__key") ) ((Provider.Type)instance).key = data.asString("__key");
					else ((Provider.Type)instance).key = Manager.of(Security.class).randomHash();
				}
				Registry.add(instance);
			});
	}
	
	protected Class<? extends Provider> category() { return Provider.class; }
	
	// =========================================
	//
	// LOCAL USERNAME / PASSWORD
	//
	// =========================================
	
	public static class Local extends Provider
	{
		public static class Type extends Provider.Type
		{
			public boolean supports(String user) { return true; }
			
			public User.Type authenticate(Data context)
			{
				if( context == null || !context.isMap() || !context.containsKey("username") || !context.containsKey("password") ) return null;
				
				User.Type user = Registry.of(User.class).get(context.asString("username"));
				if( user == null ) return null;
				Data priv = privateData(user);
				if( priv.isEmpty() && !valueOf("automatic").asBool() ) return null;
				
				String hash = Manager.of(Security.class).hash(context.asString("password"), context.asString("username"));
				if( priv.isEmpty() )	
				{	
					privateData(user, Data.map().put("password", hash));
					return user;
				}
				else
				{
					if( hash.equals(priv.asString("password")) ) return user;
					else return null;
				}
			}
		}
		
		protected Class<? extends Local.Type> defaultEntity() { return Local.Type.class; }
		protected Supplier<? extends Local.Type> defaultCreator() { return Local.Type::new; }
		
		public Template<? extends Provider.Type> template()
		{
			return super.template()
				.summary("Local identity provider")
				.description("This identity provider uses a password authentication scheme. The context data should contain the 'username' and 'password' properties.")
				;
		}
	}
}
