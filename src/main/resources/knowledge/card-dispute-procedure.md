documentId: BFS-CARD-DISPUTE-001
version: 1.0
status: TRAINING_ONLY
owner: Fraud & Dispute Operations Learning Team
effectiveDate: 2026-01-01
approvedFor: Capstone laboratory use

# Card-Not-Present Dispute Procedure (Synthetic)

## 1. Purpose
This training document describes how analysts triage card-not-present disputes
where the customer reports transactions they do not recognise. It is synthetic
and does not represent a real bank policy.

## 2. Evidence collection
Before routing, collect: transaction status and channel, card possession,
customer recognition of the merchant, device signals, geo/location anomaly
signals, authentication challenge outcome, and prior dispute frequency.
If the authentication challenge outcome is unavailable, record it as missing
information rather than assuming a result.

## 3.2 Unrecognised card-not-present transaction
When the customer denies recognising the merchant and the card remains in the
customer's possession, and at least two independent signals (new device,
geo/location anomaly, merchant risk, behavioural anomaly) are elevated, route
the case to the FRAUD_INVESTIGATION queue at HIGH risk. The pending transaction
remains flagged for review; no block or refund is issued automatically.

## 3.3 Recognised merchant
When the customer recognises the merchant, do not classify as unauthorised
use. Evaluate under the merchant/billing dispute procedure instead.

## 4. Urgency and SLA
HIGH risk card-not-present cases target a 24-hour fraud-investigation review.
MEDIUM risk cases target 48 hours. Always preserve the evidence trail and mark
the case for mandatory human review before any customer-impacting action.
