package aeonics.entity.security;

import aeonics.data.Data;
import aeonics.entity.Entity;
import aeonics.manager.Security;
import aeonics.template.Item;
import aeonics.template.Parameter;
import aeonics.template.Template;
import aeonics.util.StringUtils;

/**
 * This item plays a role in the definition of the {@link Security}.
 * It represents a role (or grant) that is given to a {@link Group} or to a {@link User}.
 * 
 * <p>There is no further meaning to the role than a label. It is a logical way to segment user access policies further down.</p>
 */
public class Role implements Item<Role.Type>
{
	/**
	 * Superclass for all role entities.
	 */
	public static class Type extends Entity
	{
		/**
		 * Hardcoded category to the {@link Role} class
		 */
		public final String category() { return StringUtils.toLowerCase(Role.class); }
	}
	
	public Class<? extends Role.Type> entity() { return Role.Type.class; }
	
	public Template<? extends Role.Type> template()
	{
		return new Template<Role.Type>(entity(), Role.class, Role.class)
			.creator(Role.Type::new)
			.summary("Role")
			.description("A role represents a high level set of security policies that apply to individual users or to a group of users.")
			.add(new Parameter("attributes")
				.summary("Attributes")
				.description("Additional attributes common to all users with this role.")
				.defaultValue(Data.map())
				.validator((data) -> data.isMap()))
			;
	}
}
