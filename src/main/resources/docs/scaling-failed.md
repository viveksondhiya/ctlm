cnfType: ALL
docType: runbook
state: SCALING
---
# CNF stuck in SCALING or scale failed

## How scaling works
Scaling is a per-CNF operation. POST /api/lcm/{cnfId}/scale publishes a SCALE command on lcm-commands.
SCALE is valid only from INSTANTIATED and moves the CNF to SCALING. POST /api/lcm/{cnfId}/complete-scale
publishes SCALE_COMPLETE, which moves the CNF from SCALING back to INSTANTIATED. There is no
NS-level scale operation.

## Symptom
A CNF stays in SCALING, or the SCALE request was accepted (HTTP 202) but nothing changed.

## Likely causes
1. The SCALE command was rejected because the CNF was not INSTANTIATED. The API still returns 202
   because the command is processed asynchronously. The rejection appears only as an audit row with
   "FAILED: Invalid transition for CNF".
2. SCALE_COMPLETE was never sent, so the CNF remains in SCALING.
3. The platform could not provide the requested resources and the scale operation timed out.
4. A FAIL event was applied, which moves the CNF to INSTANTIATION_FAILED.

## What to check
1. Read the CNF audit history (GET /api/lcm/{cnfId}/history): was SCALE applied (state SCALING)?
2. Check the CNF current state in Neo4j with GET /api/topology/entity/{id}.
3. Check cluster capacity and the CNF pod events.

## Fix
If the platform finished scaling, send POST /api/lcm/{cnfId}/complete-scale. If scaling cannot
succeed, call POST /api/lcm/{cnfId}/fail. Do not scale a CNF that is not INSTANTIATED.
