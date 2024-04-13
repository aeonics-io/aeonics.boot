package aeonics.template;

import java.util.function.Supplier;

import aeonics.data.Data;
import aeonics.entity.Entity;
import aeonics.entity.Registry;
import aeonics.util.StringUtils;

/**
 * Represents a cohesive unit combining an {@link Entity} and its associated {@link Template}.
 * 
 * <p>The Item interface acts as a blueprint for defining entities and their creation templates.
 * It encapsulates the relationship and context between an entity and its builder, ensuring
 * a structured and consistent approach to entity creation.</p>
 *
 * <p>Implementing this interface typically involves defining static inner classes for both the
 * entity and its template. These inner classes should be either public, for allowing external
 * access and subclassing, or private, to encapsulate the entity's construction within the Item
 * itself. This structure promotes a clean separation between the entity's definition and
 * its construction logic, while also providing flexibility in how entities and their templates
 * are extended and used.</p>
 *
 * <p>Best Practices:</p><ul>
 * <li>Implement the entity and template as static inner classes within the implementing class of Item.</li>
 * <li>Use public inner classes when you intend to allow subclassing.</li>
 * <li>Use private inner classes to restrict subclassing.</li>
 * <li>The template returned by {@link #template()} should create entities of the type returned by {@link #entity()}.</li>
 * </ul>
 *
 * <p>Example:</p>
 * <pre>
 * public class MyItem implements Item&lt;MyEntity&gt; {
 *     public static class MyEntity implements Entity { }
 *     public Class&lt;MyEntity&gt; entity() { return MyEntity.class; }
 *
 *     public static class MyTemplate implements Template&lt;MyEntity&gt; { }
 *     public Template&lt;MyEntity&gt; template() { return new MyTemplate(); }
 * }
 * </pre>
 * 
 * <p>Normally, the template should be immutable and should only be called once when registering in the {@link Factory}.
 * Although, it allows also to provide a partial template that should be complemented by subclasses if need be.</p>
 * 
 * <p>Example with a final template:</p>
 * <pre>
 * private static Template&lt;MyEntity&gt; template = new Template&lt;MyEntity&gt;();
 * public Template&lt;MyEntity&gt; template() { return template; }
 * </pre>
 * In this case, the template is constructed only once.
 * 
 * <p>Example with a partial template:</p>
 * <pre>
 * public Template&lt;MyEntity&gt; template() { return new MyTemplate(); }
 * </pre>
 * In this case, a new instance of the template is provided every time, this allows subclasses to complement it as such:
 * <pre>
 * public Template&lt;MyEntity&gt; template() { return super.template().summary("This is the sub-template"); }
 * </pre>
 * 
 * <p>The static method {@link #from(Class, Class, Supplier)} allows to declare an Item with a default template based on the entity class.
 * This is a way to provide an Item from within an Entity definition (reversed pattern).</p>
 * <pre>
 * public class MyEntity extends Entity {
 *     public static Item&lt;MyEntity&gt; item() {
 *         return Item.from(MyItemCategory.class, MyEntity.class, MyEntity::new);
 *     }
 * }
 * </pre>
 *
 * @param <T> the supertype of entity this Item extends
 */
public interface Item<T extends Entity>
{
	/**
	 * Returns the template to build the target entity.
	 * <p>This method should ultimately be used to provide the final entity template.
	 * Although, it may also provide a partial template that subclassed may complement.</p>
	 * @return the matching entity template
	 */
	public Template<? extends T> template();
	
	/**
	 * Returns the target entity class definition.
	 * @return the entity class definition
	 */
	public Class<? extends T> entity();
	
	/**
	 * Returns an item with a default template based on the target entity implementation.
	 * The item template is automatically added to the {@link Factory} and all instances it creates are automatically added to the {@link Registry}.
	 * 
	 * @param <X> the entity target type
	 * @param category the entity category. It is the entity category as registered in the Factory and Registry. See {@link Factory#of(String)} and {@link Registry#of(String)}.
	 * @param target the target entity type. It is the entity instance to create and it will be used as the entity type. See {@link Factory#get(String)}.
	 * @param creator the custom instance creator that provides new instance of the target entity.
	 * @return an item with a default template
	 */
	public static <X extends Entity> Item<X> from(Class<? extends Item<? super X>> category, Class<X> target, Supplier<X> creator)
	{
		return new Item<X>()
		{
			@SuppressWarnings({ "rawtypes", "unchecked" })
			private Template<? extends X> template = Factory.add(
				new Template(target, StringUtils.toLowerCase(target), StringUtils.toLowerCase(category))
				{
					public X build(Data data) { return (X) Registry.add(super.build(data)); } 
				}.creator(creator));
			public Template<? extends X> template() { return template; }
			public Class<? extends X> entity() { return target; }
		};
	}
}
