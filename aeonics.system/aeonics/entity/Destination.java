package aeonics.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import aeonics.data.Data;
import aeonics.template.Channel;
import aeonics.template.Item;
import aeonics.util.StringUtils;

/**
 * This class represents the Destination of data. It is the termination point of a data flow.
 * <p>Every time some data is available the {@link Type#accept(Message, String)} method will be called.</p>
 * <p>Be careful that multiple calls to the {@link Type#accept(Message, String)} method may happen in parallel.
 * If your implementation is not thread safe, you should add proper thread safety (example with a <code>synchronized</code> block statement).</p>
 */
public abstract class Destination implements Item<Destination.Type>
{
	/**
	 * Superclass template for destinations
	 * @param <T> the destination type
	 */
	public static class Template<T extends Destination.Type> extends aeonics.template.Template<T>
	{
		public Template(Class<? extends T> target, Class<? extends Item<? super T>> type)
		{
			super(target, type, Destination.class);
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
		
		public Data export()
		{
			Data i = Data.map();
			for( Channel x : inputs ) i.put(x.name(), x.export());
			
			return super.export()
				.put("inputs", i);
		}
	}
	
	/**
	 * Superclass for all destination entities.
	 */
	public static abstract class Type extends Entity
	{
		/**
		 * This method is called when data is available. The input channel is provided as a hint on the intended behavior.
		 * @param message the input message
		 * @param input the input channel name
		 */
		public abstract void accept(Message message, String input);
		
		/**
		 * Hardcoded category to the {@link Destination} class
		 */
		public final String category() { return StringUtils.toLowerCase(Destination.class); }
	}
	
	@Override
	public abstract Template<? extends Destination.Type> template();
}
