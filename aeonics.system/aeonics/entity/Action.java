package aeonics.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import aeonics.data.Data;
import aeonics.template.Channel;
import aeonics.template.Item;
import aeonics.template.Parameter;
import aeonics.template.Relationship;
import aeonics.util.StringUtils;

/**
 * This entity represents an Action taken against data. It is an intermediate step of a data flow.
 * <p>Every time some data is available the {@link Type#accept(Message, String, Set)} method will be called.</p>
 * <p>Be careful that multiple calls to the {@link Type#accept(Message, String, Set)} method may happen in parallel.
 * If your implementation is not thread safe, you should add proper thread safety (example with a <code>synchronized</code> block statement).</p>
 */
public abstract class Action implements Item<Action.Type>
{
	/**
	 * Superclass template for actions
	 * @param <T> the action type
	 */
	public static class Template<T extends Action.Type> extends aeonics.template.Template<T>
	{
		public Template(Class<? extends T> target, Class<? extends Item<? super T>> type)
		{
			super(target, type, Action.class);
			add(new Relationship("actions")
				.category(Action.class)
				.summary("Linked Actions")
				.description("List of action entities that are directly connected to this queue.")
				.add(new Parameter("input")
					.summary("Input Channel")
					.description("The name of the input channel of the target action."))
				.add(new Parameter("output")
					.summary("Output Channel")
					.description("The name of the input channel to which this action is bound.")));
			add(new Relationship("destinations")
				.category(Destination.class)
				.summary("Linked Destinations")
				.description("List of destination entities that are directly connected to this queue.")
				.add(new Parameter("input")
					.summary("Input Channel")
					.description("The name of the input channel of the target destination."))
				.add(new Parameter("output")
					.summary("Output Channel")
					.description("The name of the input channel to which this action is bound.")));
		}
		
		/**
		 * List of input channels
		 */
		private List<Channel> inputs = new ArrayList<>();
		
		/**
		 * Returns the list of input channels for this flow item
		 * @return the list of input channels for this flow item
		 */
		public List<Channel> inputs() { return inputs; }
		
		/**
		 * Adds an input channel
		 * @param channel the channel to add
		 * @return this
		 */
		public Template<T> input(Channel channel)
		{
			Objects.requireNonNull(channel);
			for( Channel c : inputs ) if( c.name().equals(channel.name()) ) throw new IllegalArgumentException("Duplicate channel");
			inputs.add(channel);
			return this;
		}
		
		/**
		 * List of output channels
		 */
		private List<Channel> outputs = new ArrayList<>();
		
		/**
		 * Returns the list of output channels for this flow item
		 * @return the list of output channels for this flow item
		 */
		public List<Channel> outputs() { return outputs; }
		
		/**
		 * Adds an output channel
		 * @param channel the channel to add
		 * @return this
		 */
		public Template<T> output(Channel channel)
		{
			Objects.requireNonNull(channel);
			for( Channel c : outputs ) if( c.name().equals(channel.name()) ) throw new IllegalArgumentException("Duplicate channel");
			outputs.add(channel);
			return this;
		}
		
		public Data export()
		{
			Data i = Data.map();
			for( Channel x : inputs ) i.put(x.name(), x.export());
			
			Data o = Data.map();
			for( Channel x : outputs ) o.put(x.name(), x.export());
			
			return super.export()
				.put("inputs", i)
				.put("output", o);
		}
	}
	
	/**
	 * Superclass for all action entities.
	 */
	public static abstract class Type extends Entity
	{
		/**
		 * This method is called when data is available. The input channel is provided as a hint on the intended behavior,
		 * and the list of meaningful output channels is also provided as a hint.
		 * @param message the input data
		 * @param input the input channel name
		 * @param outputs the list of meaningful output channels
		 * @return a map with all output channels bound to a message. Any channel may be included in the response, with or without messgage (null).
		 * Although, for sobriety, it is best if only requested output channels that did produce a message be included in the result.
		 */
		public abstract Map<String, Message> accept(Message message, String input, Set<String> outputs);
		
		/**
		 * Hardcoded category to the {@link Action} class
		 */
		public final String category() { return StringUtils.toLowerCase(Action.class); }
	}
	
	@Override
	public abstract Template<? extends Action.Type> template();
}
