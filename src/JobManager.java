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

	//FIFO queue of upcoming job requests:
	public final LinkedList<JobRequest> jobQueue = new LinkedList<JobRequest>();
	public final HashMap<String, ArrayList<Integer>> serverAvailability = new HashMap<String, ArrayList<Integer>>();
	public final ArrayList<Tuple<String, ArrayList <Integer>>> remainingRequiredServers = new ArrayList<>(); //Stores remaining servers required for a job

	@Override
	public void specifyJob(JobRequest job) {
		lock.lock();
		try{
			jobQueue.add(job);
			JobRequest frontJob = jobQueue.peek();
			remainingRequiredServers.clear();   //Making sure the remainingRequiredServers list is empty before adding in required servers for a new job while checking for sufficient servers
			boolean sufficientServers = checkSufficientServers(frontJob);
			
			if (sufficientServers){
				signalAllServers();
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
			if (!serverAvailability.containsKey(type)){
				ArrayList<Integer> serverIDList = new ArrayList<Integer>();
                serverIDList.add(ID);
				serverAvailability.put(type, serverIDList);
			}
			else{
				serverAvailability.get(type).add(ID);
				Collections.sort(serverAvailability.get(type), Collections.reverseOrder());
			}
			
			if (!jobQueue.isEmpty()){  //If there is a job in the queue
				if (remainingRequiredServers.isEmpty()){  //and if there are no remaining servers required for the job (i.e. no job is currently being processed)
					JobRequest frontJob = jobQueue.peek();
					remainingRequiredServers.clear();  //Making sure the remainingRequiredServers list is empty before adding in required servers for a new job while checking for sufficient servers
					boolean sufficientServers = checkSufficientServers(frontJob);

					if (sufficientServers){
						signalAllServers(); //One signal will be lost in this signalAllServers call, but it will not affect the functionality
					}
					else{
						remainingRequiredServers.clear();  //Always keep the remainingRequiredServers list empty if a job cannot be processed
					}
				}
				else{
					try{
						serverCond.await(); //If there are remaining servers required for a job (i.e. a job is currently being processed), the server thread will wait to be assigned to the job
					}
					catch (InterruptedException e){
						e.printStackTrace();
						Thread.currentThread().interrupt();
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

			serverAvailability.get(type).remove(serverAvailability.get(type).indexOf(ID));
			if (serverAvailability.get(type).isEmpty()){
				serverAvailability.remove(type);
			}

			//Get the name of the job that the server thread is assigned to
			String jobName = jobQueue.peek().jobName;

			//When a server thread reaches this stage of the code, it could only mean that it has been "assigned" to a job and that the job has enough servers to be processed. This job will be gradually "processed" by all the awakened server threads that follow this one (If the current thread is not the last thread required to complete "procesing" this job). 
			if (remainingRequiredServers.isEmpty()){      //If the current server thread is the last thread required to complete the job and that it has finally completely "processed" the job, the remainingRequiredServers list will be empty
				jobQueue.poll();  //Remove the completed job (first job) from the jobQueue only when the last required server thread has completed the current job
				if (!jobQueue.isEmpty()){
					JobRequest nextJob = jobQueue.peek();
					boolean sufficientServers = checkSufficientServers(nextJob);
					if (sufficientServers){
						signalAllServers();  //If there exist next n number of server threads that have already been signaled previously but the previous job has already been completed by the current thread, then by calling signalAllServers, n number of signals will be lost (since we are calling signal() based on the number of available servers (regardless if all of them are waiting or not, which some might have been signaled) we currently have) but this will not affect the functionality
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
	private class Tuple <T, U> {
		private T t;
		private U u;

		public Tuple(T t, U u){
			this.t = t;
			this.u = u;
		}

		public T getFirst(){
			return t;
		}

		public U getSecond(){
			return u;
		}
	}

	private boolean isEligibleForJob(ArrayList<Tuple<String, ArrayList <Integer>>> remainingRequiredServers, String serverType, int serverID){  //Check if the server thread is eligible to be assigned to a job and if it is, decrement the number of servers of this type required. If all servers of this type have been assigned, remove the tuple from the list
		if (remainingRequiredServers.isEmpty()){
			return false;
		}

		Iterator<Tuple<String, ArrayList <Integer>>> iterator = remainingRequiredServers.iterator();  //Iterate through the list of remaining servers required
		while (iterator.hasNext()){
			Tuple<String, ArrayList <Integer>> tuple = iterator.next();
			if (tuple.getFirst().equals(serverType)){
				if (tuple.getSecond().contains(serverID)){
					tuple.getSecond().remove(Integer.valueOf(serverID));
					if (tuple.getSecond().isEmpty()){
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

	private boolean checkSufficientServers(JobRequest job){
		if (serverAvailability.isEmpty()){
			return false;
		}

		boolean sufficient = false;
		for (Map.Entry<String, Integer> entry : job.entrySet()){
			String serverType = entry.getKey();
			int serverCount = entry.getValue();
			if (serverAvailability.containsKey(serverType)){
				if (serverAvailability.get(serverType).size() >= serverCount){
					ArrayList<Integer> requiredServerIDList = new ArrayList<Integer>(serverAvailability.get(serverType).subList(0, serverCount));
					remainingRequiredServers.add(new Tuple<String, ArrayList <Integer>>(serverType, requiredServerIDList));
					sufficient = true;
				}
				else{
					sufficient = false;
					break;
				}
			}
			else{
				sufficient = false;
				break;
			}
		}

		return sufficient;
	}

	private void signalAllServers(){
		int totalServersWaiting =0;   //Total number of servers waiting to be signalled
		for (Map.Entry<String, ArrayList<Integer>> entry : serverAvailability.entrySet()){
			totalServersWaiting += entry.getValue().size();    
		}

		for (int i = 0; i < totalServersWaiting; i++){  //Signal each and every server thread waiting to be signalled so that all of them (or some of them) can be can be assigned to the job and be relased
			serverCond.signal();
		}
	}
}
