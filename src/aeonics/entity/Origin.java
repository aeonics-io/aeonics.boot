package aeonics.entity;

import java.io.Closeable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import aeonics.data.Data;
import aeonics.manager.Executor;
import aeonics.manager.Logger;
import aeonics.manager.Manager;
import aeonics.manager.Monitor;
import aeonics.manager.Network;
import aeonics.manager.Scheduler;
import aeonics.manager.Executor.Task;
import aeonics.template.Channel;
import aeonics.template.Item;
import aeonics.template.Parameter;
import aeonics.template.Relationship;
import aeonics.util.Internal;
import aeonics.util.StringUtils;
import aeonics.util.Tuple;

/**
 * This class represents the Origin of data. It is the starting point of a data flow. 
 * <p>For each mew message, you should call the {@link Type#emit(Message, String)} method to inject data in the system, 
 * which will transfer the message according to the related topics.</p>
 * <p>This class offers an incomplete {@link Template} that defines the relationship with {@link Topic}. 
 * You should thus extend this template in your implementation.</p>
 */
public abstract class Origin implements Item<Origin.Type>
{
	/**
	 * Superclass template for actions
	 * @param <T> the action type
	 */
	public static class Template<T extends Origin.Type> extends aeonics.template.Template<T>
	{
		public Template(Class<? extends T> target, Class<? extends Item<? super T>> type)
		{
			super(target, type, Origin.class);
			add(new Relationship("topics")
				.category(Topic.class)
				.summary("Topics")
				.description("The list of output channel to topic link. Multiple topics can be bound to the same channel and one topic can be bound to mulriple channels.")
				.add(new Parameter("channel")
					.summary("Channel")
					.description("The name of the output channel to which this topic is bound.")
				)
			);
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
		public Origin.Template<T> output(Channel channel)
		{
			Objects.requireNonNull(channel);
			for( Channel c : outputs ) if( c.name().equals(channel.name()) ) throw new IllegalArgumentException("Duplicate channel");
			outputs.add(channel);
			return this;
		}
		
		public Data export()
		{
			Data o = Data.map();
			for( Channel x : outputs ) o.put(x.name(), x.export());
			
			return super.export()
				.put("output", o);
		}
	}
	
	/**
	 * Superclass for all origin entities.
	 * The {@link #emit(Message, String)} method will publish the message in the topic specified in the entity relationships.
	 */
	public static abstract class Type extends Entity implements Closeable
	{
		/**
		 * This method will call the {@link Topic.Type#publish(Message)} method of all topics that are bound to the specified channel.
		 * @param message the message to publish
		 * @param channel the name of the output channel
		 */
		public void emit(Message message, String channel)
		{
			if( message == null ) return;
			Objects.requireNonNull(channel, "The output channel name is invalid.");
			
			Manager.of(Monitor.class).count(this);
			
			// implement the relationship iteration manually
			// to avoid creating iterator instances
			
			Tuple<List<Data>, Relationship> r = this.relationships().get("topics");
			if( r == null || r.a.size() == 0 ) return;
			
			if( r.a.size() == 1 )
			{
				Data data = r.a.get(0);
				if( channel.equals(data.asString("channel")) )
				{
					Topic.Type t = Registry.of(Topic.class).get(data.asString("id"));
					if( t != null )
					{
						try { t.publish(message); }
						catch(Exception e)
						{
							Manager.of(Logger.class).severe(Topic.class, e);
							Manager.of(Logger.class).severe("DISCARD", "MESSAGE DISCARDED");
							// TODO : discard ?
						}
					}
					else
					{
						Manager.of(Logger.class).severe("DISCARD", "MESSAGE DISCARDED");
						// TODO : discard ?
					}
				}
			}
			else
			{
				List<Topic.Type> matches = new ArrayList<Topic.Type>(); 
				for( Data data : r.a )
				{
					if( channel.equals(data.asString("binding")) )
					{
						Topic.Type t = Registry.of(Topic.class).get(data.asString("id"));
						if( t != null ) matches.add(t);
					}
				}
				
				if( matches.size() == 0 )
				{
					Manager.of(Logger.class).severe("DISCARD", "MESSAGE DISCARDED");
					// TODO : discard ?
				}
				
				for( int i = matches.size()-1; i >= 0 ; i-- )
				{
					try { matches.get(i).publish(i > 0 ? message.clone() : message); }
					catch(Exception e)
					{
						Manager.of(Logger.class).severe(Queue.class, e);
						Manager.of(Logger.class).severe("DISCARD", "MESSAGE DISCARDED");
						// TODO : discard ?
					}
				}
			}
		}
		
		/**
		 * Internal state:
		 *  0: stopped
		 *  1: starting
		 *  2: started
		 *  3: stopping
		 */
		private int state = 0;
		
		/**
		 * Returns whether or not this Origin is in the stopped state.
		 * @return true if this Origin is stopped
		 */
		public boolean stopped() { return state == 0; }
		/**
		 * Signals that this Origin is stopped.
		 * @param value true if this Origin is stopped.
		 */
		@Internal
		public void stopped(boolean value) { if( value ) state = 0; }
		/**
		 * Returns whether or not this Origin is in the starting state.
		 * @return true if this Origin is starting
		 */
		public boolean starting() { return state == 1; }
		/**
		 * Signals that this Origin is starting.
		 * @param value true if this Origin is starting.
		 */
		@Internal
		public void starting(boolean value) { if( value ) state = 1; }
		/**
		 * Returns whether or not this Origin is in the started state.
		 * @return true if this Origin is started
		 */
		public boolean started() { return state == 2; }
		/**
		 * Signals that this Origin is started.
		 * @param value true if this Origin is started.
		 */
		@Internal
		public void started(boolean value) { if( value ) state = 2; }
		/**
		 * Returns whether or not this Origin is in the stopping state.
		 * @return true if this Origin is stopping
		 */
		public boolean stopping() { return state == 3; }
		/**
		 * Signals that this Origin is stopping.
		 * @param value true if this Origin is stopping.
		 */
		@Internal
		public void stopping(boolean value) { if( value ) state = 3; }
		
		/**
		 * Starts this Origin entity.
		 * The Origin can only be started if it is currently stopped, otherwise it does nothing.
		 * Implementations are responsible to set and maintain the internal state.
		 */
		public abstract void start();
		
		/**
		 * Stops this Origin entity.
		 * The Origin can only be stopped if it is currently running, otherwise it does nothing.
		 * Implementations are responsible to set and maintain the internal state.
		 */
		public abstract void stop();
		
		/**
		 * Calls {@link #stop()}
		 */
		public void close() { stop(); }
		
		/**
		 * Hardcoded category to the {@link Origin} class
		 */
		public final String category() { return StringUtils.toLowerCase(Origin.class); }
	}
	
	public abstract Origin.Template<? extends Origin.Type> template();
	
	public Class<? extends Origin.Type> entity() { return Origin.Type.class; }
	
	// =========================================
	//
	// BACKGROUND ORIGIN
	//
	// =========================================
	
	/**
	 * This class represents a data Origin that runs in the background in order to collect data and inject it in the system.
	 * <p>You should implement the {@link #run()} method and call the {@link #emit(Message, String)} method to inject data in the system.</p>
	 */
	public static abstract class Background extends Origin.Type implements Runnable
	{
		/**
		 * A reference to the thread in which this Origin is running.
		 */
		private Task<Void> task = null;
		
		public void start()
		{
			synchronized(this)
			{
				if( !stopped() ) return;
				starting(true);
				if( task == null ) task = Manager.of(Executor.class).background(() ->
				{
					started(true);
					while( !stopping() )
					{
						try
						{
							run();
						}
						catch(Exception e)
						{
							Manager.of(Logger.class).severe(getClass(), e);
						}
						
						if( !stopping() )
						{
							// in case there was an error in run() do not loop too fast
							try { Thread.sleep(1000); }
							catch(InterruptedException e) { }
						}
					}
					stopped(true);
				});
			}
		}
		
		public void stop()
		{
			synchronized(this)
			{
				if( !started() ) return;
				stopping(true);
				if( task != null ) task.cancel();
			}
		}
	}
	
	// =========================================
	//
	// NETWORK SERVER ORIGIN
	//
	// =========================================
	
	/**
	 * This class represents a data Origin that listens for network data.
	 * <p>If the connection is interrupted, this endpoint will attempt to reconnect every second (unless it is stopped).</p>
	 * <p>You should implement the {@link #connect()} method and call the {@link #emit(Message, String)} method to inject data in the system.</p>
	 */
	public static abstract class NetworkServer extends Origin.Type
	{
		/**
		 * A reference to the network server.
		 */
		private Network.Server server = null;
		
		/**
		 * Returns a server network connection. 
		 * @return a server network connection
		 * @throws Exception if an error happens while establishing the connection
		 */
		public abstract Network.Server connect() throws Exception;
		
		public void start()
		{
			synchronized(this)
			{
				if( !stopped() ) return;
				starting(true);
				start2();
			}
		}
		
		private void start2()
		{
			synchronized(this)
			{
				if( !starting() ) return;
				try
				{
					server = connect();
					server.onClose().then((s) ->
					{
						if( !stopping() && !stopped() )
						{
							Manager.of(Scheduler.class).in((t) -> 
							{
								// restart
								starting(true);
								start2();
							}, 1000);
						}
					});
					started(true);
				}
				catch(Exception e)
				{
					Manager.of(Logger.class).severe(getClass(), e);
					if( !stopping() && !stopped() )
					{
						Manager.of(Scheduler.class).in((t) -> 
						{
							// restart
							starting(true);
							start2();
						}, 1000);
					}
				}
			}
		}
		
		public void stop()
		{
			synchronized(this)
			{
				stopping(true);
				if( server != null )
				{
					try { server.close(); } catch(Exception e) { }
				}
				stopped(true);
			}
		}
	}
	
	// =========================================
	//
	// NETWORK CLIENT ORIGIN
	//
	// =========================================
	
	/**
	 * This class represents a data Origin that connects to a remote network endpoint to fetch data.
	 * <p>If the connection is interrupted, this endpoint will attempt to reconnect every second (unless it is stopped).</p>
	 * <p>You should implement the {@link #connect()} method and call the {@link #emit(Message, String)} method to inject data in the system.</p>
	 */
	public static abstract class NetworkClient extends Origin.Type
	{
		/**
		 * A reference to the network connection.
		 */
		private Network.Connection connection = null;
		
		/**
		 * Returns a network connection. 
		 * @return a network connection
		 * @throws Exception if an error happens while establishing the connection
		 */
		public abstract Network.Connection connect() throws Exception;
		
		public void start()
		{
			synchronized(this)
			{
				if( !stopped() ) return;
				starting(true);
				start2();
			}
		}
		
		private void start2()
		{
			synchronized(this)
			{
				if( !starting() ) return;
				try
				{
					connection = connect();
					connection.onClose().then((s) ->
					{
						if( !stopping() && !stopped() )
						{
							Manager.of(Scheduler.class).in((t) -> 
							{
								// restart
								starting(true);
								start2();
							}, 1000);
						}
					});
					started(true);
				}
				catch(Exception e)
				{
					Manager.of(Logger.class).severe(getClass(), e);
					if( !stopping() && !stopped() )
					{
						Manager.of(Scheduler.class).in((t) -> 
						{
							// restart
							starting(true);
							start2();
						}, 1000);
					}
				}
			}
		}
		
		public void stop()
		{
			synchronized(this)
			{
				stopping(true);
				if( connection != null )
				{
					try { connection.close(); } catch(Exception e) { }
				}
				stopped(true);
			}
		}
	}
}
