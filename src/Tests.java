//////////////////////////////////////////////////////////////////////////////////////////////////////////////
//
//        EXAMPLE TESTS
//        Provided as examples ONLY
//
//        NOTE: 1. When these tests are run with the original JobManager.java file they 
//                 will fail to produce the correct output (i.e. that described in the tests below).
//				   As the JobManager supplied has no code in its .serverLogin() method, calls to this 
//                 method will return immediately (thereby 'releasing' ALL server threads to continue).
//              2. You must write your own tests here to make sure that your JobManager.java meets the UR
//              3. You may use any Java SE17 libraries or code in THIS Tests.java file but the only concurrent, 
//				   thread safe classes you may use in JobManager.java are ReentrantLock and its Condition variables.
//
//////////////////////////////////////////////////////////////////////////////////////////////////////////////
//
// v001 11/10/2024




import java.util.concurrent.ConcurrentLinkedQueue;

public class Tests {
	//Declare global list of events to log ServerThread completions in:
	ConcurrentLinkedQueue<String> events;	//"wait-free" FIFO queue
	String threadName = Thread.currentThread().getName();
			
	public void exampleUR2Test (){
		// This test 
		//   1. starts four ServerThreads of type = "ComputeServer" and one of type "StorageServer"
		//           Each of these threads calls: manager.serverLogin(type, ID);
		//   2. main thread sleeps to allow ServerThreads to start and run
		//   3. One job is specified ("job01") that requires two ComputeServers and one StorageServer
		//           jobName=job01, job={ComputeServer=2, StorageServer=1}
		//   4. Your JobManager should now release two ComputeServers and one StorageServer to run
		//   5. A ConcurrentLinkedQueue 'events' is used to collect ServerThreads events in a non-blocking way.
		//   6. The printout should be of the following form:
		//		Thread Releases:
		//				Thread-0: server_type=ComputeServer, job=job01, ID=100 -- released by jobManager.
		//				Thread-4: server_type=StorageServer, job=job01, ID=100 -- released by jobManager.
		//				Thread-1: server_type=ComputeServer, job=job01, ID=100 -- released by jobManager.
		//      Note that 
		//          a) the above lines can be in any order.
		//          b) value of ID does not matter in this example as there is only one job 
		//          c) the names of the threads ('Thread-0' etc. can change)



		events = new ConcurrentLinkedQueue<String>(); //We are using this 
		JobManager manager = new JobManager();	
		
		//Start four "ComputeServer"s and one "StorageServer":
		events.add(threadName + ": starting 4 ComputeServers and 1 StorageServer:" ); //"wait-free" FIFO queue
		for (int i=0; i < 4; i++) (new ServerThread(manager, "ComputeServer", 100)).start();
		(new ServerThread(manager, "StorageServer", 100)).start();
		
		//Sleep main to allow ServerThreads to execute:
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();} 

		//Create job request for two "ComputeServer"s and one "StorageServer":		
		JobRequest job01 = new JobRequest("job01");
		job01.put("ComputeServer", 2);
		job01.put("StorageServer", 1);	
		events.add(threadName +": calling specifyJob(" + job01.toString() + ")");	
		events.add(threadName + ": Sleeping main to allow Servers time to be released");
		events.add(threadName + ": Expect 2 ComputeServer and 1 StorageServer to be released:");	
		manager.specifyJob(job01);		
		
		//Sleep main to allow ServerThreads to complete:
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();} 

		//Now print out the event log:
		System.out.println("Event log:");
		for (String event : events) System.out.println(event);		
	}

	public void exampleUR6test (){
		// This test 
		//   1. starts five ServerThreads of type = "ComputeServer" and ID = 0 to 4
		//           Each of these threads calls: manager.serverLogin(type, ID);
		//   2. main thread sleeps to allow ComputeServers to start and run
		//   3. job01 is specified to require two ComputeServers
		//   4. main sleeps to allow job01 to release the two ComputeServers with the highest IDs (4 & 3)
		//   4. job02 is specified again to require two ComputeServers
		//   5. main sleeps to allow job02 to release the two ComputeServers with the next highest IDs (2 & 1)
		//   6. The printout should be of the following form:
		//			...
		//			Thread-4: server_type=ComputeServer, job=job01, ID=4 -- released by jobManager.
		//			Thread-3: server_type=ComputeServer, job=job01, ID=3 -- released by jobManager.
		//			...
		//			Thread-1: server_type=ComputeServer, job=job02, ID=1 -- released by jobManager.
		//			Thread-2: server_type=ComputeServer, job=job02, ID=2 -- released by jobManager.
		//	    Note that:
		//         job1's ComputeServers must have IDs of 3 & 4, but we do not know which will be released first (ID 3 or 4).
		//         Similarly, while job2's ComputeServers must have IDs of 1 & 2, we also do not know which will be released first.
		//         So:
		//			...
		//			Thread-3: server_type=ComputeServer, job=job01, ID=3 -- released by jobManager.
		//			Thread-4: server_type=ComputeServer, job=job01, ID=4 -- released by jobManager.
		//			...
		//			Thread-2: server_type=ComputeServer, job=job02, ID=2 -- released by jobManager.
		//			Thread-1: server_type=ComputeServer, job=job02, ID=1 -- released by jobManager.
		//		
		//		   would also be a correct console output.
		//	       Note that the names of the threads ('Thread-0' etc. can change)	   
		//		
		events = new ConcurrentLinkedQueue<String>(); //"wait-free" FIFO queue
		JobManager manager = new JobManager();	
		
		JobRequest job01 = new JobRequest("job01");
		job01.put("ComputeServer", 2);		
		JobRequest job02 = new JobRequest("job02");
		job02.put("ComputeServer", 2);	
		
		//Start 5 server threads:
		events.add(threadName + ": starting 5 ComputeServers, ID=[0, 1, 2, 3, 4]" );
		for (int i=0; i < 5; i++) (new ServerThread(manager, "ComputeServer", i)).start();
		//Sleep main to allow server threads to execute:
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();} //sleep 1
		events.add(threadName +": threads started, now specifying job1." );
		
		//Specify jobs:	
		events.add(threadName +": calling specifyJob(" + job01.toString() + ")");
		events.add(threadName +": expect two ComputeServers 'job01' [ID=3&4] to be released:");		
		manager.specifyJob(job01);
		//Sleep main to allow job1 server threads to complete:
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();} //sleep 2

		events.add(threadName +": job1 specified, now specifying job2." );
		events.add(threadName +": calling specifyJob(" + job02.toString() + ")");
		events.add(threadName +": expect two ComputeServers 'job02' [ID=1&2] to be released:");	
		manager.specifyJob(job02);	
		//Sleep main to allow job2 server threads to complete:
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();} //sleep 3

		System.out.println("Event log:");
		for (String event : events) System.out.println(event);		
	}

	public void testUR1() {
		// This test 
		//   1. starts five ServerThreads of type = "ComputeServer"
		//           Each of these threads calls: manager.serverLogin("ComputeServer", 0);
		//   2. main thread sleeps to allow ServerThreads to start and run
		//   3. One job is specified ("job01") that requires two ComputeServers
		//           jobName=job01, job={ComputeServer=2}
		//   4. Your JobManager should now release two ComputeServers to run
		//   5. The remaining three ComputeServers should remain blocked
		//
		events = new ConcurrentLinkedQueue<String>();
		JobManager manager = new JobManager();	
		
		// Start 5 ComputeServer threads: 
		events.add(threadName + ": starting 5 ComputeServers:" );
		for (int i=0; i < 5; i++) (new ServerThread(manager, "ComputeServer", 0)).start();

		// Sleep main to allow ServerThreads to execute:
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();} 

		// Create and specify job request for 2 ComputeServer threads:		
		JobRequest job01 = new JobRequest("job01");
		job01.put("ComputeServer", 2);	
		events.add(threadName +": calling specifyJob(" + job01.toString() + ")");		
		events.add(threadName + ": Sleeping main to allow Servers time to be released");
		events.add(threadName + ": Expect 2 ComputeServer to be released and 3 to remain blocked:");
		manager.specifyJob(job01);		
		
		// Sleep main to allow Server threads to complete:
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();} 

		System.out.println("Event log:");
		for (String event : events) System.out.println(event);		
	}

	public void testUR3N6() {
		// This test 
		//   1. creates multiple job requests and submits them before any server logins
		//   2. starts ServerThreads of different types after job submissions
		//   3. checks if jobs are executed in FIFO order even though servers login after job submissions
		//   4. This test also checks if the servers are released with highest IDs first per job. 
		//   5. In this scenario, once a job has enough resources to run, only servers with the highest IDs at the time when the program decides that the job is runnable should be released. Even if new servers (that supports the current job) with higher IDs log in while the job is still running, the job will not use these servers. 
		events = new ConcurrentLinkedQueue<String>();
		JobManager manager = new JobManager();	
		
		// Create and add jobs into jobqueue first:
		// Creating and adding job01 into jobQueue:
		JobRequest job01 = new JobRequest("job01");
		job01.put("ComputeServer", 2);
		job01.put("StorageServer", 1);
		events.add(threadName +": calling specifyJob(" + job01.toString() + ")");		
		manager.specifyJob(job01);
		
		// Creating and adding job02 into jobQueue:
		JobRequest job02 = new JobRequest("job02");
		job02.put("ComputeServer", 1);
		job02.put("NetworkServer", 2);
		events.add(threadName +": calling specifyJob(" + job02.toString() + ")");		
		manager.specifyJob(job02);
		
		// Start server threads:
		events.add(threadName + ": starting 3 ComputeServers, 1 StorageServer, and 2 NetworkServers:" );
		events.add(threadName + ": Sleeping main to allow Servers time to execute and to be released");
		events.add(threadName + ": Expect job01 to be processed first (2 ComputeServer + 1 StorageServer), using ComputeServers and StorageServer with the Highest IDs at the time when job01 has enough resources to run:");
		events.add(threadName + ": Then expect job02 to be processed (1 ComputeServer + 2 NetworkServer), using ComputeServer and NetworkServers with the Highest IDs at the time when job02 has enough resources to run:");
		for (int i=0; i < 3; i++) (new ServerThread(manager, "ComputeServer", i)).start();
		(new ServerThread(manager, "StorageServer", 0)).start();
		for (int i=0; i < 2; i++) (new ServerThread(manager, "NetworkServer", i)).start();
		
		// Sleep main to allow ServerThreads to execute and complete jobs:
		try {Thread.sleep(200);} catch (InterruptedException e) {e.printStackTrace();} 

		// Now print out the event log:
		System.out.println("Event log:");
		for (String event : events) System.out.println(event);		
	}

	public void testUR4() {
		// This test 
		//   1. mixes the order of job additions and server logins
		//   2. checks if jobs are still executed in FIFO order regardless of when the servers become available
		//
		events = new ConcurrentLinkedQueue<String>();
		JobManager manager = new JobManager();	
		
		// Create and add the first job: job01 into jobQueue:
		JobRequest job01 = new JobRequest("job01");
		job01.put("ComputeServer", 2);
		job01.put("StorageServer", 1);
		events.add(threadName +": calling specifyJob(" + job01.toString() + ")");		
		manager.specifyJob(job01);
		
		// Start some server threads (1 ComputeServer and 1 StorageServer):
		events.add(threadName + ": starting 1 ComputeServer and 1 NetworkServer:" );
		(new ServerThread(manager, "StorageServer", 0)).start();
		(new ServerThread(manager, "NetworkServer", 0)).start();

		// Sleep to let threads run:
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();}
		
		// Create and add the second job: job02 into jobQueue:
		JobRequest job02 = new JobRequest("job02");
		job02.put("ComputeServer", 1);
		job02.put("NetworkServer", 1);
		events.add(threadName +": calling specifyJob(" + job02.toString() + ")");		
		manager.specifyJob(job02);
		
		// Start more server threads (1 ComputeServer), no servers should be released yet as job01 needs 2 ComputeServers and 1 StorageServer (only 1 ComputeServer, 1 StorageServer and 1 NetworkServer are available after this): 
		// Even if job02 has the required resources, it should wait for job01 to complete first (FIFO order): 
		events.add(threadName + ": starting 1 ComputeServer:" );
		(new ServerThread(manager, "ComputeServer", 0)).start();

		// Sleep to let threads run:
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();}

		// Create and add the third job: job03 into jobQueue:
		JobRequest job03 = new JobRequest("job03");
		job03.put("ComputeServer", 1);
		events.add(threadName +": calling specifyJob(" + job03.toString() + ")");		
		manager.specifyJob(job03);

		// Start more server threads (1 ComputeServer):
		events.add(threadName + ": starting 1 ComputeServer:" );
		// Expect job01 to be released first, then job02 should wait for more ComputeServers
		events.add(threadName + ": Expect job01 completed (1 ComputeServer + 1 StorageServer)");
		(new ServerThread(manager, "ComputeServer", 0)).start();
		
		// Sleep to let threads run:
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();} 

		//Job02 should still be waiting for more ComputeServers (as well as job03):
		events.add(threadName + ": job02 still waiting for resources; job03 waiting for its turn");
		
		// Start more server threads for job02:
		events.add(threadName + ": starting 1 more ComputeServer:" );
		// Expect job02 to now be completed (1 ComputeServer + 1 NetworkServer), then job03 should wait for more ComputeServers
		events.add(threadName + ": Expect job02 to now be completed (1 ComputeServer + 1 NetworkServer)");
		(new ServerThread(manager, "ComputeServer", 0)).start();
		
		// Sleep to let threads complete:
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();} 
		
		//Job03 should still be waiting for more ComputeServers:
		events.add(threadName + ": job03 still waiting for resources");

		// Start more server threads for job03:
		events.add(threadName + ": starting 1 more ComputeServer:" );
		// Expect job03 to now be completed (1 ComputeServer), then no more jobs should be waiting
		events.add(threadName + ": Expect job03 to now be completed (1 ComputeServer)");
		(new ServerThread(manager, "ComputeServer", 0)).start();

		// Sleep to let threads complete:
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();}

		// Print out the event log:
		System.out.println("Event log:");
		for (String event : events) System.out.println(event);		
	}

	public void testUR5N6() {
		// This test 
		//   1. checks that servers return the correct jobName when released
		//   2. checks that servers are released in reverse ID order
		//   3. multiple servers of different types and IDs are started
		//   4. multiple jobs with different requirements are submitted by stage
		//   5. the printout should show the servers being released in reverse ID order and with the correct job names
		//
		events = new ConcurrentLinkedQueue<String>();
		JobManager manager = new JobManager();	
		
		// Start all server threads with different Types and IDs:
		events.add(threadName + ": starting 3 ComputeServers, 1 StorageServers, and 4 NetworkServers:" );
		// ComputeServers:
		(new ServerThread(manager, "ComputeServer", 7)).start();
		(new ServerThread(manager, "ComputeServer", 5)).start();
		(new ServerThread(manager, "ComputeServer", 3)).start();
		// StorageServer:
		(new ServerThread(manager, "StorageServer", 1)).start();
		// NetworkServers:
		(new ServerThread(manager, "NetworkServer", 8)).start();
		(new ServerThread(manager, "NetworkServer", 2)).start();
		(new ServerThread(manager, "NetworkServer", 5)).start();
		(new ServerThread(manager, "NetworkServer", 11)).start();
		
		// Sleep to allow server threads to start:
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();} 
		
		events.add(threadName + ": Expect servers to return in reverse ID order and with the correct job names (JobA and JobB):");

		// Submit jobs:
		// Submit job01 that requires 2 ComputeServers and 1 StorageServer:
		JobRequest job01 = new JobRequest("JobA");
		job01.put("ComputeServer", 2);
		job01.put("StorageServer", 1);
		job01.put("NetworkServer", 1);
		events.add(threadName +": calling specifyJob(" + job01.toString() + ")");		
		events.add(threadName +": expect 2 ComputeServers 'JobA' [ID=7&5], 1 StorageServer 'JobA' [ID=1] and 1 NetworkServer 'JobA' [ID=11] to be released:");	
		manager.specifyJob(job01);

		//Sleep main to allow job1 server threads to complete job01:
		events.add(threadName + ": Sleeping main to allow Servers time to be released");
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();} 
		
		// Submit job02 that requires 1 ComputeServer and 2 NetworkServers:
		JobRequest job02 = new JobRequest("JobB");
		job02.put("ComputeServer", 1);
		job02.put("NetworkServer", 2);
		events.add(threadName +": calling specifyJob(" + job02.toString() + ")");		
		events.add(threadName +": expect 1 ComputeServer 'JobB' [ID=3] and 2 NetworkServers 'JobB' [ID=5&8] to be released:");
		manager.specifyJob(job02);
		
		//Sleep main to allow job1 server threads to complete job01:
		events.add(threadName + ": Sleeping main to allow Servers time to be released");
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();} 
		
		// Print out the event log:
		System.out.println("Event log:");
		for (String event : events) System.out.println(event);		
	}

	public void testChainReaction(){
		// This test
		//   1. submits multiple jobs with different requirements
		//   2. starts servers in a specific order
		//   3. checks that jobs are executed in FIFO order continuously (the servers are added in a way that all the jobs will have enough resources to run automatically in order of submission)
		//
		events = new ConcurrentLinkedQueue<String>();
		JobManager manager = new JobManager();	

		// Submit job01 that requires 2 ComputeServers and 1 StorageServer, adding it into jobQueue:
		JobRequest job01 = new JobRequest("Job01");
		job01.put("ComputeServer", 2);
		job01.put("StorageServer", 1);
		events.add(threadName +": calling specifyJob(" + job01.toString() + ")");
		manager.specifyJob(job01);

		// Submit job02 that requires 1 ComputeServer and 1 NetworkServer, adding it into jobQueue:
		JobRequest job02 = new JobRequest("Job02");
		job02.put("ComputeServer", 1);
		job02.put("NetworkServer", 1);
		events.add(threadName +": calling specifyJob(" + job02.toString() + ")");
		manager.specifyJob(job02);

		// Submit job03 that requires 1 ComputeServer, adding it into jobQueue: 
		JobRequest job03 = new JobRequest("Job03");
		job03.put("ComputeServer", 1);
		events.add(threadName +": calling specifyJob(" + job03.toString() + ")");
		manager.specifyJob(job03);

		// Start the following servers first: 
		// 4 ComputeServers and 1 NetworkServer
		events.add(threadName + ": starting 4 ComputeServers and 1 NetworkServer:" );
		events.add(threadName + ": Nothing should be released yet, as job01 requires 2 ComputeServers and 1 StorageServer, and even if job02 and job03 have enough resources, they should wait for job01 to complete first (FIFO order)");
		for (int i=0; i < 4; i++) (new ServerThread(manager, "ComputeServer", i)).start();
		(new ServerThread(manager, "NetworkServer", 0)).start();

		// Sleep main to allow server threads to start and run:
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();}

		// Start the following server next:
		// 1 StorageServer
		events.add(threadName + ": starting 1 StorageServer:" );
		events.add(threadName + ": Expect 2 ComputeServers 'Job01' [ID=3&2] and 1 StorageServer 'Job01' [ID=0] to be released, \n then followed by the release of 1 ComputeServer 'Job02' [ID=1] and 1 NetworkServer 'Job02' [ID=0] \n and followed by the release of 1 ComputeServer 'Job03' [ID=0]:");
		(new ServerThread(manager, "StorageServer", 0)).start();

		// Sleep main to allow server threads to start and run:
		try {Thread.sleep(100);} catch (InterruptedException e) {e.printStackTrace();}

		// Print out the event log:
		System.out.println("Event log:");
		for (String event : events) System.out.println(event);	
	}

	private class ServerThread extends Thread {
		JobManager manager;
		String type;
		int ID = 100;
		String threadName;
		ServerThread (JobManager manager, String type, int ID){
			this.manager = manager;
			this.type = type;
			this.ID = ID;
		};
		public void run(){
			this.threadName = Thread.currentThread().getName();
			events.add(threadName +": started & calling serverLogin(" + type + ", ID=" + ID + ")" );
			String job = manager.serverLogin(type, ID);
	        events.add(threadName +": server_type=" + type + ", job=" + job + ", ID=" + ID + " -- released by jobManager." );
		};	
	};
}