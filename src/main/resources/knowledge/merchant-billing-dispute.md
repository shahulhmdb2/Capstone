documentId: BFS-MERCH-DISPUTE-002
version: 1.0
status: TRAINING_ONLY
owner: Fraud & Dispute Operations Learning Team
effectiveDate: 2026-01-01
approvedFor: Capstone laboratory use

# Merchant / Billing Dispute Procedure (Synthetic)

## 1. Purpose
Synthetic procedure for disputes where the customer recognises the merchant
but disputes the goods, service, cancellation or billed amount.

## 2. Qualifying issues
Qualifying claim types include non-delivery of goods or services, cancelled
recurring billing that continued, credit not processed, and amount disputes.
The customer must recognise the merchant for this route to apply.

## 3. Required evidence
Collect the transaction record, the claimed issue, any prior contact outcome
with the merchant, and merchant dispute-rate history. Merchant risk flags do
not convert a billing dispute into a fraud case on their own.

## 4. Routing
Route qualifying cases to the MERCHANT_DISPUTE queue at MEDIUM risk with a
72-hour review target. When fulfilment evidence is contradictory or missing,
record the gap and keep the case in manual review.

## 5. Boundaries
This procedure never authorises automatic refunds, chargebacks or customer
contact. All outcomes are advisory and require human review.
