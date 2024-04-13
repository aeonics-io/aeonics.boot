package aeonics.entity.security;

import java.util.function.BiPredicate;

import aeonics.data.Data;
import aeonics.entity.Entity;
import aeonics.entity.Registry;
import aeonics.manager.Security;
import aeonics.template.Item;
import aeonics.template.Parameter;
import aeonics.template.Relationship;
import aeonics.template.Template;
import aeonics.util.StringUtils;
import aeonics.util.Tuple;

/**
 * This item plays a role in the definition of the {@link Security}.
 * It represents a rule to grant or deny access based on some condition.
 */
public abstract class Rule implements Item<Rule.Type>
{
	/**
	 * Superclass for all role entities.
	 */
	public abstract static class Type extends Entity implements BiPredicate<User.Type, Data>
	{
		/**
		 * Hardcoded category to the {@link Rule} class
		 */
		public final String category() { return StringUtils.toLowerCase(Rule.class); }
	}
	
	public Template<? extends Rule.Type> template()
	{
		return new Template<Rule.Type>(entity(), Rule.class, Rule.class);
	}
	
	// =========================================
	//
	// BASIC RULES
	//
	// =========================================
	
	public static class And extends Rule
	{
		public static class Type extends Rule.Type
		{
			public boolean test(User.Type user, Data data)
			{
				for( Tuple<Entity, Data> rule : relations("rules") )
				{
					if( !((Rule.Type)rule.a).test(user, data) )
						return false;
				}
				return true;
			}
		}
		
		public Class<? extends And.Type> entity() { return And.Type.class; }
		public Template<? extends And.Type> template()
		{
			@SuppressWarnings("unchecked")
			Template<And.Type> t = (Template<And.Type>) super.template();
			return t.creator(And.Type::new)
				.type(And.class)
				.summary("AND")
				.description("Match multiple rules with the AND conditional logic. That is, the rule matches only if all related rules also match.")
				.add(new Relationship("rules")
					.category(Rule.class)
					.summary("Rules")
					.description("Other rules to match"));
		}
	}
	
	public static class Or extends Rule
	{
		public static class Type extends Rule.Type
		{
			public boolean test(User.Type user, Data data)
			{
				for( Tuple<Entity, Data> rule : relations("rules") )
				{
					if( ((Rule.Type)rule.a).test(user, data) )
						return true;
				}
				return false;
			}
		}
		
		public Class<? extends Or.Type> entity() { return Or.Type.class; }
		public Template<? extends Or.Type> template()
		{
			@SuppressWarnings("unchecked")
			Template<Or.Type> t = (Template<Or.Type>) super.template();
			return t.creator(Or.Type::new)
				.type(Or.class)
				.summary("OR")
				.description("Match multiple rules with the OR conditional logic. That is, the rule matches if at least one of the related rules also match.")
				.add(new Relationship("rules")
					.category(Rule.class)
					.summary("Rules")
					.description("Other rules to match"));
		}
	}
	
	public static class Xor extends Rule
	{
		public static class Type extends Rule.Type
		{
			public boolean test(User.Type user, Data data)
			{
				boolean match = false;
				for( Tuple<Entity, Data> rule : relations("rules") )
				{
					if( ((Rule.Type)rule.a).test(user, data) )
					{
						if( match ) return false;
						match = true;
					}
				}
				return match;
			}
		}
		
		public Class<? extends Xor.Type> entity() { return Xor.Type.class; }
		public Template<? extends Xor.Type> template()
		{
			@SuppressWarnings("unchecked")
			Template<Xor.Type> t = (Template<Xor.Type>) super.template();
			return t.creator(Xor.Type::new)
				.type(Xor.class)
				.summary("XOR")
				.description("Match multiple rules with the XOR conditional logic. That is, the rule matches if exactly-and-only one of the related rules also match.")
				.add(new Relationship("rules")
					.category(Rule.class)
					.summary("Rules")
					.description("Other rules to match"));
		}
	}
	
	public static class MatchAll extends Rule
	{
		public static class Type extends Rule.Type
		{
			public boolean test(User.Type user, Data data)
			{
				return true;
			}
		}
		
		public Class<? extends MatchAll.Type> entity() { return MatchAll.Type.class; }
		public Template<? extends MatchAll.Type> template()
		{
			@SuppressWarnings("unchecked")
			Template<MatchAll.Type> t = (Template<MatchAll.Type>) super.template();
			return t.creator(MatchAll.Type::new)
				.type(MatchAll.class)
				.summary("Match all")
				.description("A security rule that matches everything without any conditions.");
		}
	}
	
	public static class MatchNone extends Rule
	{
		public static class Type extends Rule.Type
		{
			public boolean test(User.Type user, Data data)
			{
				return false;
			}
		}
		
		public Class<? extends MatchNone.Type> entity() { return MatchNone.Type.class; }
		public Template<? extends MatchNone.Type> template()
		{
			@SuppressWarnings("unchecked")
			Template<MatchNone.Type> t = (Template<MatchNone.Type>) super.template();
			return t.creator(MatchNone.Type::new)
				.type(MatchNone.class)
				.summary("Match none")
				.description("A security rule that does not match anything no matter what.");
		}
	}
	
	public static class MatchAttribute extends Rule
	{
		public static class Type extends Rule.Type
		{
			public boolean test(User.Type user, Data data)
			{
				if( user == null ) return false;
				
				String attribute = valueOf("attribute").asString();
				Data value = valueOf("value");
				Data attributes = user.valueOf("attributes");
				
				// user own attributes
				if( attributes.isMap() && attributes.equals(attribute, value) ) return true;
				
				// user role attributes
				for( Data r : user.relationships().get("roles").a )
				{
					Role.Type role = Registry.of(Role.class).get(r.asString("id"));
					attributes = role.valueOf("attributes");
					if( attributes.isMap() && attributes.equals(attribute, value) ) return true;
				}
				
				// group attributes
				for( Data g : user.relationships().get("groups").a )
				{
					Group.Type group = Registry.of(Group.class).get(g.asString("id"));
					attributes = group.valueOf("attributes");
					if( attributes.isMap() && attributes.equals(attribute, value) ) return true;
					
					// group role attributes
					for( Data r : group.relationships().get("roles").a )
					{
						Role.Type role = Registry.of(Role.class).get(r.asString("id"));
						attributes = role.valueOf("attributes");
						if( attributes.isMap() && attributes.equals(attribute, value) ) return true;
					}
				}
				
				return false;
			}
		}
		
		public Class<? extends MatchAttribute.Type> entity() { return MatchAttribute.Type.class; }
		public Template<? extends MatchAttribute.Type> template()
		{
			@SuppressWarnings("unchecked")
			Template<MatchAttribute.Type> t = (Template<MatchAttribute.Type>) super.template();
			return t.creator(MatchAttribute.Type::new)
				.type(MatchAttribute.class)
				.summary("Match user attribute")
				.description("A security rule that checks if a user attribute is equal to the specified value. The attribute may be inherited by one of the user groups or roles.")
				.add(new Parameter("attribute")
					.summary("Attribute name")
					.description("The name of the user attribute to match."))
				.add(new Parameter("value")
					.summary("Expected value")
					.description("The expected value of the user attribute to match"))
				;
		}
	}
	
	public static class MatchContext extends Rule
	{
		public static class Type extends Rule.Type
		{
			public boolean test(User.Type user, Data data)
			{
				if( data == null || !data.isMap() ) return false;
				
				String property = valueOf("property").asString();
				Data value = valueOf("value");
				
				return data.getNested(property).equals(value);
			}
		}
		
		public Class<? extends MatchContext.Type> entity() { return MatchContext.Type.class; }
		public Template<? extends MatchContext.Type> template()
		{
			@SuppressWarnings("unchecked")
			Template<MatchContext.Type> t = (Template<MatchContext.Type>) super.template();
			return t.creator(MatchContext.Type::new)
				.type(MatchContext.class)
				.summary("Match context")
				.description("A security rule that checks the current context data to verify if a property is equal to the specified value.")
				.add(new Parameter("property")
					.summary("Property name")
					.description("The name of the context property to match."))
				.add(new Parameter("value")
					.summary("Expected value")
					.description("The expected value of the context property to match"))
				;
		}
	}
	
	public static class AskProviders extends Rule
	{
		public static class Type extends Rule.Type
		{
			public boolean test(User.Type user, Data data)
			{
				try
				{
					for( Provider.Type provider : Registry.of(Provider.class) )
						if( provider.supports(user.id()) && !provider.check(this, user, data) )
							return false;
					return true;
				}
				catch(Exception e)
				{
					return false;
				}
			}
		}
		
		public Class<? extends AskProviders.Type> entity() { return AskProviders.Type.class; }
		public Template<? extends AskProviders.Type> template()
		{
			@SuppressWarnings("unchecked")
			Template<AskProviders.Type> t = (Template<AskProviders.Type>) super.template();
			return t.creator(AskProviders.Type::new)
				.type(AskProviders.class)
				.summary("Ask providers")
				.description("Delegates the decision to all identity providers that support the user. The rule will pass only if all applicable providers allow it.")
				;
		}
	}
}
