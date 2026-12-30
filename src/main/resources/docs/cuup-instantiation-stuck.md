cnfType: CU-UP
docType: runbook
state: INSTANTIATION_IN_PROGRESS
---
# CU-UP stuck in INSTANTIATION_IN_PROGRESS

## Symptom
The Network Service (NS) stays in INSTANTIATION_IN_PROGRESS. getCnfStatuses shows the CU-UP CNF
(neType CU-UP, subType MACRO_SUB6_CU_UP or NGDU_SUB6_CU_UP) in INSTANTIATION_IN_PROGRESS while the
other CNFs may already be INSTANTIATED.

## Likely causes on the infrastructure side
1. The deployment acknowledgement from the underlying infrastructure was not received.
2. The Kubernetes pod for the CU-UP did not reach Running state.
3. The lifecycle management acknowledgement timeout was exceeded.
4. The CU-UP does not have enough CPU or memory.

## Likely causes inside CTLM
1. The INSTANTIATION_COMPLETE message for the CU-UP on the lcm-commands topic was not consumed
   (consumer stopped or Kafka lag).
2. The message was rejected as an invalid transition. The audit history shows a row whose message
   starts with "FAILED: Invalid transition for CNF".
3. The application restarted after the NS trigger, which clears the in-memory NS tracker.

## What to check
1. Read the CU-UP audit history with GET /api/lcm/{cnfId}/history. If INSTANTIATE was applied
   (INSTANTIATION_IN_PROGRESS) but INSTANTIATION_COMPLETE is missing, the completion never arrived.
2. Check the CU-UP pod logs with kubectl logs and confirm the pod status is Running.
3. Inspect the lifecycle acknowledgement logs in the LCM orchestrator.
4. Verify the CU-UP has sufficient CPU and memory resources.

## Fix
Fix the pod or resource problem, then send POST /api/lcm/{cnfId}/complete-instantiation if the
completion event was lost. If the deployment cannot succeed, call POST /api/lcm/{cnfId}/fail. The CNF
moves to INSTANTIATION_FAILED and the NS reports INSTANTIATION_FAILED to Site Management. After the
underlying issue is resolved, trigger a new NS with a new nsId.
