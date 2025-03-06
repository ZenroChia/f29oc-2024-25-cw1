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

import java.util.LinkedList;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

public class JobManager implements Manager {
	
	//Private fields:
	//Condition variable for server threads waiting to be assigned: 
	private final ReentrantLock lock = new ReentrantLock();
	private final Condition serverCond = lock.newCondition();

	//FIFO queue of upcoming job requests:
	private final LinkedList<JobRequest> jobQueue = new LinkedList<JobRequest>();

	@Override
	public void specifyJob(JobRequest job) {
	
	}

	@Override
	public String serverLogin(String type, int ID) {
		lock.lock();
		try{
			
		}
		finally{
			lock.unlock();
		}
		//Returns name of job that this server thread is allocated to
		String jobName = "";
		return jobName;
	}

	
	
	//==================================== PRIVATE METHODS & CLASSES  ===============================================
	
	// Your inner classes and private methods here

}
