cnfType: NS
docType: runbook
state: TERMINATING
---
# NS stuck in TERMINATING or termination failed

## How NS termination works
POST /api/lcm/ns/{nsId}/terminate publishes the NS id to the lcm-ns-terminate-trigger topic.
NsTerminateConsumer then:
1. Sets the NS state to TERMINATING in Neo4j.
2. Loads the child CNFs and registers them for termination tracking.
3. For each CNF publishes two commands on lcm-commands with the CNF id as key: TERMINATE
   (INSTANTIATED to TERMINATING) and TERMINATION_COMPLETE (TERMINATING to TERMINATED).
4. When all CNFs are TERMINATED, NsStateService sets the NS to TERMINATED and publishes a callback
   with status TERMINATED. If a CNF fails, the callback status is TERMINATION_FAILED.

The CNFs are sent in reverse order of the list returned by Neo4j, but the commands go to different
Kafka partitions, so the order in which CNFs terminate is not guaranteed.

## Symptom
The NS stays in TERMINATING and no TERMINATED callback arrives.

## Likely causes
1. The NS has no child CNFs. The consumer logs "No child CNFs found" and returns without a callback,
   leaving the NS in TERMINATING.
2. A CNF was not INSTANTIATED when TERMINATE arrived. TERMINATE is only valid from INSTANTIATED, so
   a CNF in INSTANTIATION_IN_PROGRESS or INSTANTIATION_FAILED rejects it as an invalid transition
   and the audit history shows "FAILED: Invalid transition".
3. The application restarted, which clears the in-memory termination tracker.
4. A FAIL event was applied while a CNF was TERMINATING. The CNF becomes INSTANTIATION_FAILED.

## What to check
1. Get the CNF states with getCnfStatuses and read each CNF audit history.
2. Look for rejected TERMINATE or TERMINATION_COMPLETE rows.
3. Check the CNF pods and logs for the platform side of the termination.

## Fix
Make sure every CNF is INSTANTIATED before terminating the NS. To finish a single CNF, use
POST /api/lcm/{cnfId}/complete-termination. To terminate one CNF directly, use
POST /api/lcm/{cnfId}/single-cnf-terminate.
