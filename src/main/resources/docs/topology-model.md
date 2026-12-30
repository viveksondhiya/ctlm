cnfType: ALL
docType: architecture
---
# Topology model in Neo4j

## Nodes
Both Network Services (NS) and CNFs are stored as nodes with the label CnfNode. Properties: cnfId,
name, entityType (NetworkService or CNF), subType, neType, currentState, technology, vendor and
characteristics (a JSON string of the request characteristics).

## Relationships
- NS_CONTAINS: the NS contains each of its CNFs (CU-CP, CU-UP and DU).
- PARENT_OF: the CU-CP is the parent of the CU-UP and the DU.
- DEPENDS_ON: optional dependency between CNFs, managed by the topology API.

## NS types and CNFs
Each nsType creates three CNFs. The supported nsType values are "GnodeB Sub6", "GnodeB NGDU_Sub6" and
"GnodeB NGDU_CPRI_Sub6". An unknown nsType makes NS creation fail.
- GnodeB Sub6: subTypes MACRO_SUB6_CU_CP, MACRO_SUB6_CU_UP, MACRO_SUB6_DU.
- GnodeB NGDU_Sub6 and NGDU_CPRI_Sub6: subTypes NGDU_SUB6_CU_CP, NGDU_SUB6_CU_UP, NGDU_SUB6_DU.
- neType values: CU-CP, CU-UP and DU.

## CNF ids
A CNF id is the nsId plus the lower-cased subType with underscores replaced by dashes, for example
NS-1-macro-sub6-cu-cp. Because ids derive from the nsId, an nsId must not be reused after a failure.

## connect.in and connect.out
- connect.out returns the parent: CU-UP or DU gives CU-CP, CU-CP gives the NS, the NS gives nothing.
- connect.in returns the children: NS gives CU-CP, CU-UP and DU; CU-CP gives CU-UP and DU; CU-UP and DU
  give nothing.
REST: GET /api/topology/{cnfId}/connect/out, GET /api/topology/{cnfId}/connect/in and
GET /api/topology/entity/{id} return an entity with both.

## State in the topology
Neo4j stores currentState for every node. The NS trigger creates the NS and its CNFs already in
INSTANTIATION_IN_PROGRESS. GET /api/lcm/ns/{nsId}/state reads the NS state from Neo4j, and the
assistant tools getNsStatus and getCnfStatuses also read Neo4j.
