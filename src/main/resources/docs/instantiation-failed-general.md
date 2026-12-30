cnfType: ALL
docType: runbook
state: INSTANTIATION_FAILED
---
# INSTANTIATION_FAILED: general causes and recovery

## What it means
A CNF moves to INSTANTIATION_FAILED when a FAIL event is applied. In the state machine, FAIL is valid
from INSTANTIATION_IN_PROGRESS, SCALING and TERMINATING, and always leads to INSTANTIATION_FAILED.
The state name is the same whichever operation failed (instantiation, scale or termination).

## How it reaches the NS
When any child CNF reaches INSTANTIATION_FAILED, NsStateService sets the NS state to
INSTANTIATION_FAILED in Neo4j and publishes an NsCallbackEvent with status INSTANTIATION_FAILED on the
lcm-ns-callback topic. The callback is sent once per NS and contains the state of every CNF.

## Typical causes
1. The lifecycle management operation exceeded its timeout threshold.
2. A hard failure in the deployment pipeline reported by the CNF adapter.
3. Someone or something called POST /api/lcm/{cnfId}/fail.

## What to check
1. Read the failed CNF audit history (GET /api/lcm/{cnfId}/history) to see which event caused it.
2. Check the Kubernetes events and pod logs for the CNF.
3. Check the lifecycle orchestrator logs for the timeout.

## Recovery
There is no transition out of INSTANTIATION_FAILED in the state machine. Resolve the underlying
problem, then trigger a new NS instantiation with POST /api/lcm/ns/trigger using a NEW nsId. Do not
re-use the nsId of a failed NS: the CNF ids are derived from the nsId, the in-memory state machine still
holds INSTANTIATION_FAILED for them, and INSTANTIATE is not a valid event from that state, so the
retry would be rejected as an invalid transition.
