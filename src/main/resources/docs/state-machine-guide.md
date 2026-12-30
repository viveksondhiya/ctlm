cnfType: ALL
docType: state-guide
---
# CNF lifecycle state machine

Every CNF has a lifecycle state managed by LcmStateMachineService. A command is only accepted if the
event is valid for the CNF's current state. Anything else is rejected as an invalid transition.

## States
- UNINSTANTIATED: initial state, the CNF is not yet deployed.
- INSTANTIATION_IN_PROGRESS: INSTANTIATE was applied, the CNF is being deployed.
- INSTANTIATED: deployment complete, the CNF is live.
- SCALING: a scale operation is running.
- TERMINATING: a termination operation is running.
- TERMINATED: permanently stopped.
- INSTANTIATION_FAILED: a FAIL event was applied. The same state is used whether instantiation, scaling
  or termination failed.

## Valid transitions (current state, event, next state)
- UNINSTANTIATED + INSTANTIATE leads to INSTANTIATION_IN_PROGRESS.
- INSTANTIATION_IN_PROGRESS + INSTANTIATION_COMPLETE leads to INSTANTIATED.
- INSTANTIATION_IN_PROGRESS + FAIL leads to INSTANTIATION_FAILED.
- INSTANTIATED + SCALE leads to SCALING.
- INSTANTIATED + TERMINATE leads to TERMINATING.
- SCALING + SCALE_COMPLETE leads to INSTANTIATED.
- SCALING + FAIL leads to INSTANTIATION_FAILED.
- TERMINATING + TERMINATION_COMPLETE leads to TERMINATED.
- TERMINATING + FAIL leads to INSTANTIATION_FAILED.

TERMINATED and INSTANTIATION_FAILED have no outgoing transitions.

## Invalid transitions
Examples: TERMINATE on a CNF that is INSTANTIATION_IN_PROGRESS, SCALE on a CNF that is not
INSTANTIATED, or INSTANTIATE on a CNF that is already INSTANTIATED. The command is rejected, the CNF
state does not change, and an audit row is written with the target state empty and a message starting
"FAILED: Invalid transition for CNF". The REST API still returned HTTP 202 because commands are
processed asynchronously, so a rejection is visible only in the audit history.

## Where state lives
The state machine keeps CNF state in memory. The same state name is written to Neo4j (currentState) after
every transition. When an event is not valid for the in-memory state, the consumer reloads the state
from Neo4j and retries once. This handles application restarts and the fact that Neo4j is created
already in INSTANTIATION_IN_PROGRESS by the NS trigger.
