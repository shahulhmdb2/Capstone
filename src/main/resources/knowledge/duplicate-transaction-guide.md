documentId: BFS-DUPLICATE-003
version: 1.0
status: TRAINING_ONLY
owner: Fraud & Dispute Operations Learning Team
effectiveDate: 2026-01-01
approvedFor: Capstone laboratory use

# Duplicate Transaction Handling Guide (Synthetic)

## 1. Purpose
Synthetic guide for suspected duplicate or processing-error transactions.

## 2. Duplicate fingerprint
A duplicate fingerprint is formed from merchant, amount, currency and the
processing day. Two transactions sharing a fingerprint indicate a probable
duplicate or a processing error rather than unauthorised use.

## 3. Evidence
Compare the transaction timeline for each transaction ID: authorisation,
posting and settlement markers. A true duplicate usually shows identical
merchant, amount and near-identical timestamps.

## 4. Routing
Route duplicate-fingerprint cases to the PAYMENT_OPERATIONS queue at MEDIUM
risk with a 48-hour target. Record the shared fingerprint as evidence.
No automatic reversal is performed by this guide.
