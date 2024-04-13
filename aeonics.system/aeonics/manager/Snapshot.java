package aeonics.manager;

import java.util.Collection;
import java.util.function.Consumer;

import aeonics.data.Data;
import aeonics.manager.Executor.Task;
import aeonics.util.StringUtils;

/**
 * Manages restore points of the system.
 * This manager is responsible to create snapshots and to restore them.
 * Entities or Plugins that want to react to such events may add a callback handler to be notified when such events happen.
 */
public abstract class Snapshot extends Manager.Type
{
	/**
	 * Adds an event handler to react to the current snapshot phase.
	 * Implementations may store elements in the provided data object that will be persisted at the end of the snapshot phase.
	 * For isolation purposes, a new empty data object will be provided per plugin (java module scope).
	 * @param handler the snapshot handler
	 */
	abstract public void onSnapshot(Consumer<Data> handler);
	
	/**
	 * Adds an event handler to react to the current restore phase.
	 * Implementations may fetch elements from the provided data object.
	 * For isolation purposes, each plugin (java module scope) will be given its own data object.
	 * @param handler the restore handler
	 */
	abstract public void onRestore(Consumer<Data> handler);
	
	/**
	 * Creates a new snapshot using the specified suffix while the prefix is usually the date of the snapshot.
	 * 
	 * <p>Snapshots are always performed asynchronously and handlers are called sequentially.
	 * When all {@link #onSnapshot(Consumer)} handlers have executed, the returned task will complete with the final snapshot name.</p>
	 * 
	 * @param suffix the snapshot suffix (will be sanitized to contain 0 to 30 alpha numerical characters a-zA-Z0-9)
	 * @return the asynchronous snapshot task
	 */
	abstract public Task<String> create(String suffix);
	
	/**
	 * Checks if the specified snapshot exists and triggers the restore operation.
	 * 
	 * <p>Snapshots are always performed asynchronously and handlers are called sequentially.
	 * When all {@link #onRestore(Consumer)} handlers have executed, the returned task will complete.</p>
	 * 
	 * @param snapshot the snapshot name
	 * @return the asynchronous restore task
	 * @throws IllegalArgumentException if the specified snapshot does not exist
	 */
	abstract public Task<Void> restore(String snapshot);
	
	/**
	 * Lists all available snapshots
	 * @return the list of snapshots
	 */
	abstract public Collection<String> list();
	
	/**
	 * Permanently removes a snapshot
	 * @param snapshot the snapshot to remove
	 */
	abstract public void remove(String snapshot);
	
	/**
	 * Checks if a snapshot exists
	 * @param snapshot the snapshot to check
	 * @return true if the snapshot exists, false otherwise
	 */
	abstract public boolean exists(String snapshot);
	
	/**
	 * Gets the name of the latest snapshot or <code>null</code> if there are no snapshots.
	 * @return the the latest snapshot name
	 */
	abstract public String latest();
	
	/**
	 * Hardcoded value of the manager type to the {@link Snapshot} class
	 */
	public final String type() { return StringUtils.toLowerCase(Snapshot.class); }
}
