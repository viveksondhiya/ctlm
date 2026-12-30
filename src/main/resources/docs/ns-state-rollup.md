cnfType: NS
docType: state-guide
---
# How CNF states roll up to the NS state and callback

## NS states
- INSTANTIATION_IN_PROGRESS: set when the NS trigger is processed and the CNFs are deploying.
- INSTANTIATED: all child CNFs are INSTANTIATED.
- INSTANTIATION_FAILED: any child CNF reached INSTANTIATION_FAILED, or NS trigger processing failed.
- TERMINATING: set when the NS terminate trigger is processed.
- TERMINATED: all child CNFs are TERMINATED.
- TERMINATION_FAILED: termination failed.

## Who decides
NsStateService keeps an in-memory tracker of the child CNF states for each NS. After every CNF state
change, LcmCommandConsumer calls NsStateService.onCnfStateChange. The service updates the tracker and
checks:
- Instantiation: if the new state is INSTANTIATION_FAILED, the NS fails immediately. Otherwise, if all
  tracked CNFs are INSTANTIATED, the NS is INSTANTIATED.
- Termination: if all tracked CNFs are TERMINATED, the NS is TERMINATED. A CNF in
  INSTANTIATION_FAILED fails the termination callback with TERMINATION_FAILED.

## Callback to Site Management
When the NS reaches a terminal state, NsStateService updates the NS state in Neo4j and publishes an
NsCallbackEvent on the lcm-ns-callback topic with: nsId, name, type, status, message, timestamp and the
state of every CNF. The callback is sent exactly once per NS (guarded by callbackSent and
terminationCallbackSent).

## Limitations of the current version
- The tracker is in memory. After an application restart it is empty, so a pending NS may never fire
  its callback and GET /api/lcm/ns/{nsId}/status returns 404.
- If NS trigger processing throws (for example an unknown nsType), the NS is set to
  INSTANTIATION_FAILED in Neo4j but no failure callback is published.
- The three CNFs use different Kafka keys, so they may be processed in any order. The NS result does
  not depend on the order.
