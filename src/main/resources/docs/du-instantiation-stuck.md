cnfType: DU
docType: runbook
state: INSTANTIATION_IN_PROGRESS
---
# DU stuck in INSTANTIATION_IN_PROGRESS

## Symptom
The Network Service (NS) stays in INSTANTIATION_IN_PROGRESS and the DU CNF (neType DU, subType
MACRO_SUB6_DU or NGDU_SUB6_DU) is still INSTANTIATION_IN_PROGRESS.

## Likely causes on the network and infrastructure side
1. The fronthaul connection to the CU-CP could not be established.
2. The radio unit acknowledgement was not received within the expected window.
3. The VLAN configuration for the fronthaul is wrong.
4. The DU pod did not reach Running state.

## Likely causes inside CTLM
1. The DU command messages on lcm-commands were not consumed or processed.
2. An invalid transition was rejected. The audit history shows a row whose message starts with
   "FAILED: Invalid transition for CNF".
3. The application restarted after the NS trigger and the in-memory NS tracker was lost.

## What to check
1. Read the DU audit history with GET /api/lcm/{cnfId}/history and look for INSTANTIATION_COMPLETE.
2. Check fronthaul connectivity between the DU and the CU-CP.
3. Verify the VLAN configuration.
4. Inspect the DU deployment logs and the pod status.

## Fix
Correct the fronthaul or VLAN configuration and confirm the radio unit acknowledgement. If the
completion event was lost, send POST /api/lcm/{cnfId}/complete-instantiation. If the DU cannot be
recovered, call POST /api/lcm/{cnfId}/fail so the NS reports INSTANTIATION_FAILED, then trigger a new
NS with a new nsId.
