cnfType: CU-CP
docType: runbook
state: INSTANTIATION_IN_PROGRESS
---
# CU-CP stuck in INSTANTIATION_IN_PROGRESS

## Symptom
The Network Service (NS) stays in INSTANTIATION_IN_PROGRESS and the CU-CP CNF (neType CU-CP,
subType MACRO_SUB6_CU_CP or NGDU_SUB6_CU_CP) is still INSTANTIATION_IN_PROGRESS. The CU-CP is the
parent CNF in the topology: CU-UP and DU are its children (PARENT_OF relationship).

## Likely causes on the network and infrastructure side
1. The F1 interface initialization failed, so the CU-CP never confirmed it was up.
2. The VNF descriptor validation was rejected by the underlying platform.
3. The CU-CP pod did not reach Running state in Kubernetes.
4. The lifecycle acknowledgement timeout was exceeded.

On the network side the CU-CP must be fully up before CU-UP and DU can work. Note that CTLM itself
does not enforce this order: it publishes INSTANTIATE and INSTANTIATION_COMPLETE for all three CNFs
at the same time.

## Likely causes inside CTLM
1. The lcm-commands message for the CU-CP was not consumed (consumer down or Kafka lag).
2. The command was rejected as an invalid transition. The audit history then contains a row with the
   message starting "FAILED: Invalid transition for CNF".
3. The application was restarted after the NS trigger. The in-memory NS tracker is lost, so the NS
   never completes even if the CNF states in Neo4j are correct.

## What to check
1. Call getCnfStatuses for the NS and confirm the CU-CP is the CNF that is not INSTANTIATED.
2. Read the CU-CP audit history (GET /api/lcm/{cnfId}/history). If INSTANTIATE is present but
   INSTANTIATION_COMPLETE is missing, the completion event was not processed.
3. Check the CU-CP pod status and run kubectl logs on the CU-CP pod.
4. Verify the F1 interface configuration and review the VNF descriptor.

## Fix
Resolve the pod, F1 or descriptor problem. If the completion event was lost, send it manually with
POST /api/lcm/{cnfId}/complete-instantiation. If the CU-CP cannot recover, mark it failed with
POST /api/lcm/{cnfId}/fail so the NS reports INSTANTIATION_FAILED, then trigger a new NS with a new nsId.
