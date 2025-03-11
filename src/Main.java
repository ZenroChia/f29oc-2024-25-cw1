// v001 11/10/2024

public class Main {
	public static void main(String[] args) {
		Tests tests =  new Tests();
		
		System.out.println("\n\nUR1 TEST - ComputeServer Logins followed by One Job Request:");
		tests.testUR1();
		
		System.out.println("\n\nUR2 EXAMPLE TEST - Mixed Server Logins followed by Multiple Job requests:");
		tests.exampleUR2Test();

		System.out.println("\n\nUR3 TEST - Multiple Job Requests followed by Mixed Server Logins - only servers with the highest IDs at the point of time when a job is deemed to be runnable is released for that job.\nEven if new servers (that supports the current job) with higher IDs log in while the job is still running, the job will not use these servers");
		tests.testUR3N6();

		System.out.println("\n\nUR4 TEST - Any order of Server Logins and Job Requests:");
		tests.testUR4();

		System.out.println("\n\nUR5 TEST - Returned JobNames must match Job Specifications, the servers also must be released in reverse ID order - includes UR6:");
		tests.testUR5N6();
		
		System.out.println("\n\nUR6 EXAMPLE TEST - Servers must be used in Reverse ID Order:");
		tests.exampleUR6test();

		System.out.println("\n\nChain Reaction Test - Jobs should run in order of submission automatically provided there is enough resources:");
		tests.testChainReaction();
	}
}
