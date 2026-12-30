cnfType: ALL
docType: api
---
# CTLM REST API reference

## NS instantiation
POST /api/lcm/ns/trigger returns 202 Accepted and processes asynchronously. Body:
{ "nsId": "NS-1", "name": "gnb-1", "nsType": "GnodeB Sub6",
  "characteristics": [ {"name": "technology", "value": "5G"}, {"name": "vendor", "value": "X"} ] }
Valid nsType values: "GnodeB Sub6", "GnodeB NGDU_Sub6", "GnodeB NGDU_CPRI_Sub6". An invalid nsType is
still answered with 202 and fails later during processing.

## NS operations
- GET /api/lcm/ns/{nsId}/state: NS state from Neo4j.
- GET /api/lcm/ns/{nsId}/status: CNF states from the in-memory tracker. Returns 404 when the tracker is
  empty, for example after a restart.
- POST /api/lcm/ns/{nsId}/terminate: starts NS termination, returns 202.

## Per-CNF commands (all return 202 and are processed asynchronously)
- POST /api/lcm/{cnfId}/instantiate: INSTANTIATE.
- POST /api/lcm/{cnfId}/complete-instantiation: INSTANTIATION_COMPLETE.
- POST /api/lcm/{cnfId}/scale and /complete-scale: SCALE and SCALE_COMPLETE.
- POST /api/lcm/{cnfId}/terminate and /complete-termination: TERMINATE and TERMINATION_COMPLETE.
- POST /api/lcm/{cnfId}/single-cnf-terminate: publishes TERMINATE and TERMINATION_COMPLETE together.
- POST /api/lcm/{cnfId}/fail: FAIL, moves the CNF to INSTANTIATION_FAILED and fails the NS.
The optional body is { "cnfName": "...", "message": "..." }. The response echoes an expected state, not
the real one: a 202 means the command was accepted for processing, not that the transition was valid.

## CNF queries
- GET /api/lcm/{cnfId}/state: CNF state from the in-memory state machine (UNINSTANTIATED after a restart).
- GET /api/lcm/{cnfId}/history: audit rows for the CNF, newest first.

## Topology API (base path /api/topology)
- GET /entity/{id}: full entity with connect.out (parent) and connect.in (children).
- GET /{cnfId}/connect/out and /{cnfId}/connect/in.
- GET /ns: all Network Services. GET /{cnfId}: one node.
- POST /ns, POST /cnf, POST /{nsId}/cnf/{cnfId}, POST /{parentCnfId}/child/{childCnfId},
  POST /{cnfId}/dependencies/{dependsOnCnfId}: manual topology management.

## Assistant
POST /api/assistant/query with body { "question": "Why is NS-1 stuck?" } returns { "answer": "..." }.
