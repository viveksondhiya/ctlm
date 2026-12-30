cnfType: NS
docType: runbook
state: INSTANTIATION_IN_PROGRESS
---
# Network Service stays in INSTANTIATION_IN_PROGRESS

## Symptom
The NS state stays INSTANTIATION_IN_PROGRESS and no INSTANTIATED or INSTANTIATION_FAILED callback
reaches Site Management on the lcm-ns-callback topic.

## Why it happens
The NS becomes INSTANTIATED only when all three child CNFs (CU-CP, CU-UP and DU) are INSTANTIATED.
It becomes INSTANTIATION_FAILED as soon as any one CNF reaches INSTANTIATION_FAILED. Until one of
those two things happens, the NS stays INSTANTIATION_IN_PROGRESS.

## How to find the blocking CNF
1. Get the NS state: GET /api/lcm/ns/{nsId}/state (reads Neo4j).
2. Get the child CNF states with getCnfStatuses or GET /api/topology/{nsId}/connect/in.
3. The blocker is the CNF that is not INSTANTIATED. Open its runbook: cucp-instantiation-stuck,
   cuup-instantiation-stuck or du-instantiation-stuck.
4. Read that CNF's audit history: GET /api/lcm/{cnfId}/history.

## CTLM-specific causes
1. NS trigger processing failed. NsCreateConsumer marks the NS INSTANTIATION_FAILED in Neo4j but, in
   the current version, does not publish a failure callback to Site Management. Typical reason: an
   unknown nsType. Supported nsType values are "GnodeB Sub6", "GnodeB NGDU_Sub6" and
   "GnodeB NGDU_CPRI_Sub6".
2. Application restart. The NS tracker (nsTracker, cnfToNs, callbackSent) is in memory only. After a
   restart the NS may never reach INSTANTIATED and no callback is sent, even if all CNFs are
   INSTANTIATED in Neo4j. GET /api/lcm/ns/{nsId}/status then returns 404 because it reads the tracker.
3. Kafka consumer stopped or lagging on the lcm-commands topic.
4. A command was rejected as an invalid transition (audit row with "FAILED: Invalid transition").

## Fix
Fix the blocking CNF, or call POST /api/lcm/{cnfId}/fail to fail it and send the failure callback.
After a restart, complete the remaining CNFs manually with POST /api/lcm/{cnfId}/complete-instantiation
(note that the NS callback may still not fire because the tracker was lost), or trigger a new NS with
a new nsId.
