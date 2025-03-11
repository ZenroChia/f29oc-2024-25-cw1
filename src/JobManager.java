// v001 11/10/2024

	//	To implement the required concurrent functionality, your JobManager must use two Extrinsic Monitor classes:
	//			java.util.concurrent.locks.Condition;
	//			java.util.concurrent.locks.ReentrantLock;
	//	Note that you must not use the signalAll() method (as this creates inefficient polling activity).
	//
	//	No other thread-safe,  synchronised or scheduling classes or methods may be used. In particular:
	//	•	The keyword synchronized, and other classes from the package java.util.concurrent must be not be used. 
	//	•	Thread.Sleep() and any other methods that affect thread scheduling must not be used.
	//	•	“Busy waiting” techniques, such as spinlocks, must not be used. 
	//	Other non-thread-safe classes from SE17 may be used, e.g. LinkedLists, HashMaps and ArrayLists 
 	//	(these are unsynchronised and therefore not thread-safe).

    //See the Coursework spec for full list of constraints marking penalties

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.Map;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

public class JobManager implements Manager {
	
	//Private fields:
	//Condition variable for server threads waiting to be assigned: 
	private final ReentrantLock lock = new ReentrantLock();
	private final Condition serverCond = lock.newCondition();

	//Stores job requests in order of arrival:
	public final LinkedList<JobRequest> jobQueue = new LinkedList<JobRequest>();  
	//HashMap of server types and their available server IDs:
	public final HashMap<String, ArrayList<Integer>> serverAvailability = new HashMap<String, ArrayList<Integer>>();
	//List of remaining servers required for a an active (currently running) job (ID's of required servers are stored in an inner ArrayList):
	public final ArrayList<Tuple<String, ArrayList <Integer>>> remainingRequiredServers = new ArrayList<>(); 

	@Override
	public void specifyJob(JobRequest job) {
		lock.lock();
		try{
			jobQueue.add(job);  //Add the new job to the queue
			JobRequest frontJob = jobQueue.peek();  //Get the job at the front of the queue (this job could be the newly added job, if it is the only job in the queue)
			remainingRequiredServers.clear();   //Making sure the remainingRequiredServers list is empty before adding in required servers for a new job while checking for sufficient servers
			boolean sufficientServers = checkSufficientServers(frontJob);  //Check if there are enough servers currently available to process the front job
			
			if (sufficientServers){  //If enough servers to process the job
				signalAllServers();  //Signal all waiting server threads 
			}
			else{
				remainingRequiredServers.clear();  //Always keep the remainingRequiredServers list empty if a job cannot be processed
			}
		}
		finally{
			lock.unlock();
		}
	}

	@Override
	public String serverLogin(String type, int ID) {
		lock.lock();
		try{
			if (!serverAvailability.containsKey(type)){  //If this is the first server of its type to be added, then add the server type and the associated (addded) ID to the availability map
				ArrayList<Integer> serverIDList = new ArrayList<Integer>();
                serverIDList.add(ID);  
				serverAvailability.put(type, serverIDList);  
			}
			else{  //If servers of this type are already registered, then add the new server ID to the its associated server type in the list of available servers
				serverAvailability.get(type).add(ID);  
				Collections.sort(serverAvailability.get(type), Collections.reverseOrder());  //To maintain the order of server IDs of each type in descending order
			}
			
			if (!jobQueue.isEmpty()){  //If there is a job in the queue
				if (remainingRequiredServers.isEmpty()){  //and if there are no remaining servers required for the job (i.e. no job is currently being processed)
					JobRequest frontJob = jobQueue.peek();  //Get the job at the front of the queue
					remainingRequiredServers.clear();  //Making sure the remainingRequiredServers list is empty before adding in required servers for a new job while checking for sufficient servers
					boolean sufficientServers = checkSufficientServers(frontJob);  //Check if there are currently enough servers available for the current first job

					if (sufficientServers){  //If there is enough servers for the job
						signalAllServers(); //Signal all waiting server threads, one signal will be lost in this signalAllServers call, but it will not affect the functionality
					}
					else{
						remainingRequiredServers.clear();  //Always keep the remainingRequiredServers list empty if a job cannot be processed
					}
				}
				else{  //If the remainingRequiredServers list is not empty (i.e. a job is currently being processed), put the current server thread on await (the current server thread is not needed for the current job)
					try{
						serverCond.await(); 
					}
					catch (InterruptedException e){
						e.printStackTrace();
						Thread.currentThread().interrupt();  //Resets the interrupted status
					}
				}
			}

			while (!isEligibleForJob(remainingRequiredServers, type, ID)){  //If the server thread is not eligible to be assigned to a job, it will wait
				try{
					serverCond.await(); //Server thread waits to be assigned to a job
				}
				catch (InterruptedException e){
					e.printStackTrace();
					Thread.currentThread().interrupt();
				}
			}

			//At this point, the server has been technically "assigned" to a job, remove this server from the availability list
			serverAvailability.get(type).remove(serverAvailability.get(type).indexOf(ID));  
			if (serverAvailability.get(type).isEmpty()){  //If there are no more servers of this type in the availability list, then remove the server type completely from the availability list
				serverAvailability.remove(type);  
			}

			//Get the name of the job that the server thread is assigned to
			String jobName = jobQueue.peek().jobName;

			//When a server thread reaches this stage of the code, it could only mean that it has been "assigned" to a job and that the job has enough servers to be processed. This job will be gradually "processed" by all the awakened server threads that follow this one (If the current thread is not the last thread required to complete "procesing" this job). 
			if (remainingRequiredServers.isEmpty()){      //If the current server thread is the last thread required to complete the job and that it has finally completely "processed" the job, the remainingRequiredServers list will be empty
				jobQueue.poll();  //Remove the completed job (first job) from the jobQueue only when the last required server thread has completed the current job
				if (!jobQueue.isEmpty()){  //If there are still more jobs in the queue
					JobRequest nextJob = jobQueue.peek();  
					boolean sufficientServers = checkSufficientServers(nextJob);  //Check if there is enough servers for the next job
					if (sufficientServers){  //If there is enough servers
						signalAllServers();  //Signal all waiting server threads, if there exist next n number of server threads that have already been signaled previously but the previous job has already been completed by the current thread, then by calling signalAllServers, n number of signals will be lost (since we are calling signal() based on the number of available servers (regardless if all of them are waiting or not, which some might have been signaled) we currently have) but this will not affect the functionality
					}
					else{
						remainingRequiredServers.clear();  //Always keep the remainingRequiredServers list empty if a job cannot be processed
					}
				}
			}

			//Returns name of job that this server thread is allocated to
			return jobName;
		}
		finally{
			lock.unlock();
		}
	}

	
	
	//==================================== PRIVATE METHODS & CLASSES  ===============================================
	
	// Your inner classes and private methods here
	private class Tuple <T, U> {  //Tuple class to store pairs of values
		private T t;  //First element of the tuple
		private U u;  //Second element of the tuple

		public Tuple(T t, U u){  //Constructor
			this.t = t;
			this.u = u;
		}

		public T getFirst(){  //Get the first element of the tuple
			return t;
		}

		public U getSecond(){  //Get the second element of the tuple
			return u;
		}
	}

	//Check if the current server thread (its type and its ID) is eligible to be assigned to a job and if it is, remove this server from the list of remaining required servers by the current job and returns a true. Else, if the server thread is not eligible to be assigned to the job, return false
	private boolean isEligibleForJob(ArrayList<Tuple<String, ArrayList <Integer>>> remainingRequiredServers, String serverType, int serverID){  //Check if the server thread is eligible to be assigned to a job and if it is, decrement the number of servers of this type required. If all servers of this type have been assigned, remove the tuple from the list
		if (remainingRequiredServers.isEmpty()){  //If there are no servers required (no active job)
			return false;  //Server is not eligible to proceed, returns a false
		}

		Iterator<Tuple<String, ArrayList <Integer>>> iterator = remainingRequiredServers.iterator();  //Iterate through the list of remaining servers required
		while (iterator.hasNext()){
			Tuple<String, ArrayList <Integer>> tuple = iterator.next();  //Get the next available tuple of server type and required IDs
			if (tuple.getFirst().equals(serverType)){  //If the current server type matches the required type
				if (tuple.getSecond().contains(serverID)){  //If the required ID list contains this server's ID, that is, if the current server thread is required for the job
					tuple.getSecond().remove(Integer.valueOf(serverID));  //Remove this server ID of the associated type from the remainingRequiredServers list
					if (tuple.getSecond().isEmpty()){  //If no more servers (server IDs) of this type is/are needed, then remove the tuple of this server type entirely from the list
						iterator.remove();  
					}
					return true;  
				}
				else{
					return false;  //If the current server thread type is required but its ID is not in the list of required servers for the job, then it is not eligible to be assigned to the job
				}
			}
		}
		return false;  //If the server thread type is not required for the job, then it is not eligible to be assigned to the job
	}

	//Check if there are sufficient servers available to process the given job, if there are, add all the required servers of the given job to the remainingRequiredServers list and return a true. Else, return a false (the remainingRequiredServers may contain some incomplete server type and IDs for the current job after returning a flase, but this is tackled by the main functions where the remainingRequiredServers list will be cleared on false return)
	private boolean checkSufficientServers(JobRequest job){  
		if (serverAvailability.isEmpty()){  //If there are no available servers
			return false;  //Not enough servers
		}

		boolean sufficient = false;  //Flag to check if we have sufficient servers
		for (Map.Entry<String, Integer> entry : job.entrySet()){  //For each server type required by the job
			String serverType = entry.getKey();  //Get the server type
			int serverCount = entry.getValue();  //Get the number of servers required for the current type required
			if (serverAvailability.containsKey(serverType)){  //If there are servers of this type available
				if (serverAvailability.get(serverType).size() >= serverCount){  //If the servers of this type is enough to support the job
					ArrayList<Integer> requiredServerIDList = new ArrayList<Integer>(serverAvailability.get(serverType).subList(0, serverCount));  //Get the required server IDs of the current type for the current job (the IDs are sorted in descending order) and add them into a list (ArrayList)
					remainingRequiredServers.add(new Tuple<String, ArrayList <Integer>>(serverType, requiredServerIDList));  //Add the server type and the list of required server IDs of that type to the remainingRequiredServers list
					sufficient = true;  //sets the sufficeint flag to true
				}
				else{  //If there is not enough servers of this type to support the job (i.e. the server type exists but the number of servers of this type is less than the required number of servers for the job), then set the sufficient flag to false and break the loop
					sufficient = false;  
					break;  
				}
			}
			else{  //If there is no servers of this type available at all (i.e. the server type required by the job does not exist in the availability list), then set the sufficient flag to false and break the loop
				sufficient = false;  
				break;  
			}
		}

		return sufficient;  //Return the flag. True if there are enough servers to support the job, false otherwise
	}

	//Signal all waiting server threads to wake all of them up 
	private void signalAllServers(){  
		int totalServersWaiting = 0;   //Gets the total number of servers that are available (regardless if they are waiting or not)
		for (Map.Entry<String, ArrayList<Integer>> entry : serverAvailability.entrySet()){  
			totalServersWaiting += entry.getValue().size();  
		}

		for (int i = 0; i < totalServersWaiting; i++){  //Signal each and every server thread waiting to be signalled so that all of them (or some of them) can be can be assigned to the job and be relased
			serverCond.signal();
		}
	}
}
