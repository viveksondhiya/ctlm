cnfType: ALL
docType: architecture
---
# Kafka topics and message flow in CTLM

## Topics
- lcm-ns-create-trigger: NS create request from Site Management. Key = nsId. Producer: LcmController
  through KafkaProducerService. Consumer: NsCreateConsumer. 3 partitions.
- lcm-commands: per-CNF lifecycle commands (INSTANTIATE, INSTANTIATION_COMPLETE, SCALE, SCALE_COMPLETE,
  TERMINATE, TERMINATION_COMPLETE, FAIL). Key = cnfId. Producers: LcmController, NsCreateConsumer,
  NsTerminateConsumer. Consumer: LcmCommandConsumer. 3 partitions.
- lcm-ns-callback: NS result sent back to Site Management (INSTANTIATED, INSTANTIATION_FAILED,
  TERMINATED, TERMINATION_FAILED). Key = nsId. Producer: NsStateService.
- lcm-ns-terminate-trigger: NS terminate request, the message is the nsId string. Key = nsId. Consumer:
  NsTerminateConsumer. Note: KafkaConfig declares a topic named lcm-ns-terminate-trihher (typo), so this
  topic is created only by broker auto-creation.
- lcm-state-changes: declared but unused, reserved for future use.

All consumers use the group id lcm-orchestrator and auto-offset-reset=earliest.

## Instantiation flow
1. POST /api/lcm/ns/trigger returns 202 and publishes to lcm-ns-create-trigger.
2. NsCreateConsumer creates the NS and three CNFs in Neo4j, registers them in NsStateService, and for
   each CNF publishes two messages to lcm-commands: INSTANTIATE and INSTANTIATION_COMPLETE.
3. LcmCommandConsumer applies each event to the state machine, updates Neo4j, writes an audit row and
   notifies NsStateService.
4. When all CNFs are INSTANTIATED, NsStateService publishes the callback on lcm-ns-callback.

## Why the key is the cnfId
Kafka guarantees order only within one partition, and messages with the same key go to the same
partition. Using the cnfId as key means INSTANTIATE is always processed before INSTANTIATION_COMPLETE
for the same CNF. Messages for different CNFs may be processed in any order.

## Delivery semantics
Delivery is at least once: a message can be delivered again after a failure. A repeated event is
rejected as an invalid transition and logged as a FAILED audit row, which is harmless but noisy. There
is no dead-letter topic and no outbox in the current version.

## Where to look when something is stuck
Check that the consumer is running and not lagging on lcm-commands, and read the CNF audit history.
