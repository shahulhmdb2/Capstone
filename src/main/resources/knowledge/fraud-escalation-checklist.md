documentId: BFS-FRAUD-ESC-004
version: 1.0
status: TRAINING_ONLY
owner: Fraud & Dispute Operations Learning Team
effectiveDate: 2026-01-01
approvedFor: Capstone laboratory use

# Fraud Escalation & Evidence Checklist (Synthetic)

## 1. Purpose
Synthetic checklist for escalating suspected unauthorised payment activity.

## 2. Escalation signals
Escalate to FRAUD_INVESTIGATION when two or more independent signal families
are high severity: device (new device), geo (impossible travel or distance
anomaly), customer behaviour (velocity spike, new payee pattern) or merchant
risk (elevated dispute rate). A single signal is not sufficient.

## 3. Contradictions
When signals contradict each other — for example a device flag conflicts with
the customer's known pattern — record the contradiction, reduce confidence
and prefer manual review over an automated route.

## 4. Evidence checklist
Every escalation must record: the signals observed, their provenance, the
transactions involved, retrieved policy citations, and the missing items the
investigator still needs (for example authentication challenge outcome).

## 5. Boundaries
The assistant recommends; the investigator decides. This checklist never
triggers card blocks, credits or account restrictions automatically.
