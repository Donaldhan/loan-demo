# 1. 客户 + KYC
CUSTOMER=$(curl -s -X POST localhost:8080/api/customers \
  -H 'Content-Type: application/json' \
  -d '{"fullName":"Juan Dela Cruz","mobile":"09171234567"}' | jq -r .id)

curl -s -X POST localhost:8080/api/customers/$CUSTOMER/kyc \
  -H 'Content-Type: application/json' \
  -d '{"idType":"PASSPORT","idNumber":"P1234567"}'

# 2. 授信 20,000 PHP
curl -s -X POST localhost:8080/api/customers/$CUSTOMER/credit-account \
  -H 'Content-Type: application/json' \
  -d '{"limit":20000.00,"currency":"PHP"}'

# 3. 借款 10,000 PHP / 12 期
curl -s -X POST localhost:8080/api/loans \
  -H 'Content-Type: application/json' \
  -d "{\"customerId\":\"$CUSTOMER\",\"amount\":10000.00,\"termMonths\":12,\"purpose\":\"working capital\"}"

# 4. 计提一天利息并偿还首期
curl -s -X POST localhost:8080/api/loans/{loanId}/interest-accruals
curl -s -X POST localhost:8080/api/loans/{loanId}/repayments \
  -H 'Content-Type: application/json' -d '{"amount":1033.33}'

# 5. 触发四类对账
curl -s -X POST 'localhost:8080/api/reconciliation/tasks/run-all?businessDate=2026-12-09'
