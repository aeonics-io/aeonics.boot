package aeonics.entity;

import java.util.Map;
import java.util.Set;

import aeonics.template.Relationship;

/**
 * This entity represents a logical Flow to process data. It has its own input and output channels but it also contains other {@link Queue}, 
 * {@link Action} and {@link Destination} entities that participate to the logical flow.
 * 
 */
public class Flow extends Action
{
	public static class Type extends Action.Type
	{
		public Map<String, Message> accept(Message message, String input, Set<String> outputs)
		{
			// TODO : implement flow as action
			throw new RuntimeException("Not implemented");
		}
	}
	
	public Class<? extends Action.Type> entity() { return Flow.Type.class; }
	
	private Template<Flow.Type> template = new Template<Flow.Type>(Flow.Type.class, Flow.class)
		.creator(Flow.Type::new)
		.summary("Flow")
		.description("Flows regroup Queues, Actions and Destinations into a logical runtime context. "
			+ "Meanwhile, Flows can also be embeded in another flow as an Action")
		.add(new Relationship("queues")
			.summary("Queues")
			.description("The list of queues that are considered to be part of this flow."))
		;
	
	public Template<Flow.Type> template() { return template; }
}
