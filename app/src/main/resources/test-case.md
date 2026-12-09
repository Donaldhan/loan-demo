# KYC
```json
{
"id": "e6922321efdb44a8a7ef2d8b3d6b1bb6",
"customerId": "84ce6e77f89e4504b1d833b42e1c0b54",
"idType": "PASSPORT",
"idNumberMasked": "****4567",
"status": "VERIFIED",
"submittedAt": "2026-12-09T05:18:29.323006Z",
"verifiedAt": "2026-12-09T05:18:29.323006Z"
}
```

# 授信
```json
{
"id": "88445bae62fa42ed8aa49a5aa336d61c",
"customerId": "84ce6e77f89e4504b1d833b42e1c0b54",
"creditLimitMinor": 2000000,
"availableMinor": 2000000,
"frozenMinor": 0,
"usedMinor": 0,
"currency": "PHP",
"status": "ACTIVE",
"version": 0,
"createdAt": "2026-12-09T05:18:29.339030Z",
"updatedAt": "2026-12-09T05:18:29.339030Z",
"consistent": true
}
```

# 借贷
```json

{
"loan": {
"id": "d9c47333e8c746e49a9ec40dde192b32",
"loanNo": "LN-20261209131829-f72a1d",
"customerId": "84ce6e77f89e4504b1d833b42e1c0b54",
"creditAccountId": "88445bae62fa42ed8aa49a5aa336d61c",
"principalMinor": 1000000,
"annualRate": 0.240000,
"termMonths": 12,
"currency": "PHP",
"repaymentMethod": "EQUAL_PRINCIPAL",
"outstandingPrincipalMinor": 1000000,
"accruedInterestMinor": 0,
"status": "ACTIVE",
"overdueDays": 0,
"version": 3,
"createdAt": "2026-12-09T05:18:29.356237Z",
"updatedAt": "2026-12-09T05:18:29.399824Z"
},
"payment": {
"id": "14251eb53ec243308b2664123ddfeaf8",
"paymentNo": "PAY-20261209131829-007ba8",
"bizType": "DISBURSEMENT",
"bizId": "d9c47333e8c746e49a9ec40dde192b32",
"loanId": "d9c47333e8c746e49a9ec40dde192b32",
"customerId": "84ce6e77f89e4504b1d833b42e1c0b54",
"amountMinor": 1000000,
"currency": "PHP",
"channel": "SIMULATED",
"status": "SUCCESS",
"channelTradeNo": "CH43439834f09c48",
"failureReason": null,
"createdAt": "2026-12-09T05:18:29.379951Z",
"updatedAt": "2026-12-09T05:18:29.383235Z",
"version": 1
}
} 
```


# 计息

curl -s -X POST localhost:8080/api/loans/{loanId}/interest-accruals


```sh
 curl -s -X POST localhost:8080/api/loans/d9c47333e8c746e49a9ec40dde192b32/interest-accruals

```

```json
{
    "id": "eb2ddf5a2dfb44d898a574e9e1918446",
    "loanId": "d9c47333e8c746e49a9ec40dde192b32",
    "accrualDate": "2026-12-09",
    "principalBaseMinor": 1000000,
    "annualRate": 0.24,
    "interestMinor": 658,
    "status": "POSTED",
    "createdAt": "2026-12-09T05:31:34.088163Z"
}
```

# 还款


curl -s -X POST localhost:8080/api/loans/{loanId}/repayments \
-H 'Content-Type: application/json' -d '{"amount":1033.33}'


```sh
curl -s -X POST localhost:8080/api/loans/d9c47333e8c746e49a9ec40dde192b32/interest-accruals

```


```json

{
  "loan": {
    "id": "d9c47333e8c746e49a9ec40dde192b32",
    "loanNo": "LN-20261209131829-f72a1d",
    "customerId": "84ce6e77f89e4504b1d833b42e1c0b54",
    "creditAccountId": "88445bae62fa42ed8aa49a5aa336d61c",
    "principalMinor": 1000000,
    "annualRate": 0.24,
    "termMonths": 12,
    "currency": "PHP",
    "repaymentMethod": "EQUAL_PRINCIPAL",
    "outstandingPrincipalMinor": 916667,
    "accruedInterestMinor": 0,
    "status": "ACTIVE",
    "overdueDays": 0,
    "version": 5,
    "createdAt": "2026-12-09T05:18:29.356237Z",
    "updatedAt": "2026-12-09T05:33:13.930077Z"
  },
  "payment": {
    "id": "be3e5cad41b64f68a4840b32829413c8",
    "paymentNo": "PAY-20261209133313-36c633",
    "bizType": "REPAYMENT",
    "bizId": "RP-20261209133313-f87312",
    "loanId": "d9c47333e8c746e49a9ec40dde192b32",
    "customerId": "84ce6e77f89e4504b1d833b42e1c0b54",
    "amountMinor": 103333,
    "currency": "PHP",
    "channel": "SIMULATED",
    "status": "SUCCESS",
    "channelTradeNo": "CH86a4937c3d854f",
    "failureReason": null,
    "createdAt": "2026-12-09T05:33:13.909744Z",
    "updatedAt": "2026-12-09T05:33:13.914442Z",
    "version": 1
  },
  "repayment": {
    "id": "4dae9ca587784344bdfefad0ed494413",
    "repaymentNo": "RP-20261209133313-f87312",
    "loanId": "d9c47333e8c746e49a9ec40dde192b32",
    "customerId": "84ce6e77f89e4504b1d833b42e1c0b54",
    "paymentOrderId": "be3e5cad41b64f68a4840b32829413c8",
    "amountMinor": 103333,
    "principalMinor": 83333,
    "interestMinor": 20000,
    "feeMinor": 0,
    "currency": "PHP",
    "status": "ALLOCATED",
    "createdAt": "2026-12-09T05:33:13.925862Z"
  }
}
```

# 对账
```json
[{
"id": "ab20308194424a0585703dbae3c62967",
"taskNo": "REC-20261209131829-b4eef1",
"reconciliationType": "LOAN_REPAYMENT",
"businessDate": "2026-12-09",
"currency": "PHP",
"sourceSystem": "LOAN",
"targetSystem": "REPAYMENT",
"status": "CLOSED",
"totalCount": 1,
"matchedCount": 1,
"unmatchedCount": 0,
"startedAt": "2026-12-09T05:18:29.452961Z",
"finishedAt": "2026-12-09T05:18:29.457706Z"
},
{
"id": "583d3277dd5b4522a387d021fee3773f",
"taskNo": "REC-20261209131829-1580a8",
"reconciliationType": "PAYMENT_CHANNEL",
"businessDate": "2026-12-09",
"currency": "PHP",
"sourceSystem": "PLATFORM_PAYMENT",
"targetSystem": "PAYMENT_CHANNEL",
"status": "CLOSED",
"totalCount": 1,
"matchedCount": 1,
"unmatchedCount": 0,
"startedAt": "2026-12-09T05:18:29.457742Z",
"finishedAt": "2026-12-09T05:18:29.460592Z"
},
{
"id": "05de0442b22f4fd6a51f10df2d373566",
"taskNo": "REC-20261209131829-2e7e53",
"reconciliationType": "PAYMENT_LEDGER",
"businessDate": "2026-12-09",
"currency": "PHP",
"sourceSystem": "PAYMENT",
"targetSystem": "LEDGER",
"status": "CLOSED",
"totalCount": 1,
"matchedCount": 1,
"unmatchedCount": 0,
"startedAt": "2026-12-09T05:18:29.460627Z",
"finishedAt": "2026-12-09T05:18:29.469002Z"
},
{
"id": "d484f10ab4bf4bd7b11b5fa2befaf95d",
"taskNo": "REC-20261209131829-46a5fc",
"reconciliationType": "GL_SUBLEDGER",
"businessDate": "2026-12-09",
"currency": "PHP",
"sourceSystem": "GENERAL_LEDGER",
"targetSystem": "SUBLEDGER",
"status": "CLOSED",
"totalCount": 2,
"matchedCount": 2,
"unmatchedCount": 0,
"startedAt": "2026-12-09T05:18:29.469045Z",
"finishedAt": "2026-12-09T05:18:29.478608Z"
}]

```