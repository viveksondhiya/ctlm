cnfType: ALL
docType: architecture
---
# Audit trail of state transitions

## What is recorded
LcmCommandConsumer writes one audit row to the relational database (table lcm_audit_log) every time it
processes a command for a CNF, whether the command succeeded or was rejected.

## Row fields
- cnfId: the CNF the command was for.
- fromState: the CNF state before the command.
- toState: the CNF state after the command. It is empty for a rejected command.
- event: the lifecycle event, for example INSTANTIATE or INSTANTIATION_COMPLETE.
- message: free text. For a rejected command it starts with "FAILED:" followed by the reason, for
  example "FAILED: Invalid transition for CNF '...': state=INSTANTIATED, event=INSTANTIATE".
- timestamp: set automatically when the row is created.

## How to read it
GET /api/lcm/{cnfId}/history returns the rows for one CNF, newest first.

## What a healthy instantiation looks like
For a CNF, two rows: UNINSTANTIATED to INSTANTIATION_IN_PROGRESS on INSTANTIATE, then
INSTANTIATION_IN_PROGRESS to INSTANTIATED on INSTANTIATION_COMPLETE.

## What the history tells you when something is stuck
- INSTANTIATE present, INSTANTIATION_COMPLETE missing: the completion event was not delivered or not
  processed, so the CNF is waiting on the platform acknowledgement.
- A row with an empty toState and a message starting "FAILED": a command was rejected because it was not
  valid for the current state (for example a duplicate or out-of-order event, or SCALE on a CNF that is
  not INSTANTIATED).
- No rows at all: no command for this CNF has been consumed yet, so check the Kafka consumer and the
  lcm-commands topic.
- A FAIL event row: someone or something marked the CNF failed, and the CNF is INSTANTIATION_FAILED.
