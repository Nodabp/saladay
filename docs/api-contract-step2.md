# 2단계 API 계약: 서버 주도 주문·결제

서버(`server/`)와 키오스크 프론트(`front/`)가 이 문서를 기준으로 동시에 작업합니다. 계약을 바꿔야 하면 구현하는 쪽이 이 문서를 고치고 보고에 적습니다.

## 원칙

- 가격·할인·포인트·주문 상태는 **서버만** 계산하고 바꿉니다. 클라이언트가 보낸 금액·상태는 신뢰하지 않습니다.
- 결제 승인 성공 여부는 서버가 토스 승인 API 응답으로 판단합니다. 승인 요청 금액은 서버가 저장한 `payableAmount`입니다.
- 결제 확인은 **멱등**입니다. 같은 `paymentKey`로 다시 호출하면 이미 처리된 결과를 그대로 돌려줍니다(새로고침, 재시도 대비).
- 오류는 RFC 9457 ProblemDetail(`application/problem+json`)이며 `code` 속성을 붙입니다. 프론트는 `code`로 분기하고 `detail`을 한국어 안내로 보여줍니다.
- SMS 발송 API와 주문번호로 전화번호를 조회하는 API는 **없앱니다**.
- 기존 `/api/menus`(별칭 `/api/menus/all`)는 그대로입니다.

## 공통 타입

```jsonc
// OrderItemRequest
{ "menuId": 1, "quantity": 2, "options": [ { "optionId": 10, "quantity": 1 } ] }

// QuoteLine
{
  "menuId": 1, "menuName": "닭가슴살 샐러드",
  "unitPrice": 8900, "optionsPrice": 1000, "quantity": 2,
  "discountAmount": 500, "lineTotal": 19300,
  "options":   [ { "optionId": 10, "name": "아보카도 추가", "extraPrice": 1000, "quantity": 1 } ],
  "discounts": [ { "discountId": 3, "name": "오픈 기념", "amount": 500 } ]
}
```

`lineTotal = (unitPrice + optionsPrice) * quantity - discountAmount`
`payableAmount = subtotalAmount - discountAmount - pointsUsed` (subtotal은 할인 전 합계)

## 엔드포인트

### 회원 식별 `POST /api/members/identify`
요청 `{ "phoneNumber": "01012345678" }` (숫자만, 010으로 시작하는 11자리)
없으면 새로 만들고 있으면 그대로 돌려줍니다.
응답 200 `{ "memberId": 7, "maskedPhone": "010-****-5678", "availablePoints": 1200, "newMember": false }`
오류 400 `INVALID_PHONE`

### 가격 미리보기 `POST /api/orders/quote`
요청 `{ "memberId": 7 | null, "pointsToUse": 0, "items": [OrderItemRequest] }`
응답 200 `{ "lines": [QuoteLine], "subtotalAmount", "discountAmount", "pointsUsed", "payableAmount", "availablePoints": 1200 | null, "orderName": "닭가슴살 샐러드 외 1건" }`
DB에 아무것도 저장하지 않습니다.

### 주문 생성 `POST /api/orders`
요청은 quote와 같습니다. 서버가 다시 계산해 `CREATED` 주문을 저장합니다.
응답 201 `{ "orderNumber": "SD20261205-000123", "pickupNumber": 123, "status": "CREATED", "payableAmount": 19300, "orderName": "...", "quote": { ...quote 응답 } }`
- `orderNumber`는 토스 `orderId`로 그대로 씁니다(영숫자·`-`·`_`, 6~64자).
- `pickupNumber`는 매장 기준 하루 단위 증가 번호이며 완료 화면에 크게 표시합니다.
- `payableAmount`가 0이면(포인트 전액 사용) 결제 없이 바로 `PAID`로 만들고 `status: "PAID"`를 돌려줍니다. 프론트는 결제 화면을 건너뛰고 완료 화면으로 갑니다.

### 주문 조회 `GET /api/orders/{orderNumber}`
응답 200 `{ "orderNumber", "pickupNumber", "status", "payableAmount", "orderName", "failureReason": null }`
오류 404 `ORDER_NOT_FOUND`

### 주문 취소 `POST /api/orders/{orderNumber}/cancel`
`CREATED`, `PAYMENT_FAILED` 상태만 취소합니다(키오스크 화면의 결제 전 취소). 결제된 주문은 관리자 기능에서 다룹니다.
응답 200 주문 조회와 같은 형태. 오류 409 `ORDER_NOT_CANCELLABLE`

### 토스 결제 승인 `POST /api/payments/toss/confirm`
요청 `{ "paymentKey": "...", "orderId": "SD20261205-000123", "amount": 19300 }` (토스 successUrl 쿼리 그대로)
서버 처리: 주문 조회 → 상태 확인 → 금액이 `payableAmount`와 같은지 확인 → 토스 승인 API 호출 → 성공 시 `PAID`, 재고 차감, 포인트 사용·적립 기록 / 실패 시 `PAYMENT_FAILED`와 사유 저장.
응답 200 주문 조회와 같은 형태(`status: "PAID"`).
오류
- 400 `AMOUNT_MISMATCH` (승인 호출 안 함)
- 409 `ORDER_NOT_PAYABLE` (이미 취소됨 등)
- 402 `PAYMENT_REJECTED` (토스가 거절, `tossCode` 속성에 토스 오류 코드)
- 502 `PAYMENT_GATEWAY_ERROR` (토스 통신 실패·타임아웃, 상태는 바꾸지 않음: 재시도 가능)

### 토스 결제 실패 기록 `POST /api/payments/toss/fail`
요청 `{ "orderId": "...", "code": "PAY_PROCESS_CANCELED", "message": "..." }` (토스 failUrl 쿼리)
`CREATED` 주문을 `PAYMENT_FAILED`로 바꾸고 사유를 저장합니다. 응답 200 주문 조회 형태.

## 업무 규칙

- **품절**: 재고 0, 수동 품절, 비활성 메뉴, 노출 기간 밖이면 quote·주문 생성이 409 `MENU_UNAVAILABLE`(`menuId` 속성 포함).
- **옵션**: 해당 메뉴의 옵션이 아니면 400 `INVALID_OPTION`. 필수 옵션 누락 400 `REQUIRED_OPTION_MISSING`. 수량은 1~`max_quantity`.
- **수량**: 메뉴당 1~99. 빈 장바구니 400 `EMPTY_CART`.
- **할인**: 기간 안의 활성 할인 중 메뉴·카테고리·전체 대상 적용. 기존 api `DiscountService`/`PriceService` 규칙을 참고해 옮기고, 판단한 규칙을 서버 README에 적습니다.
- **포인트**: 회원만 사용. 보유량·결제 금액 초과 시 400 `INSUFFICIENT_POINTS`. 적립률은 기존 api `PointService` 규칙을 옮기고 결제 완료(`PAID`) 시점에만 적립합니다. 사용분도 `PAID` 시점에 차감 기록합니다(결제 전 취소 시 복원할 것이 없도록).
- **재고**: `PAID` 시점에 차감(낙관적 락). 결제 승인 후 재고가 부족해진 드문 경우는 주문은 유지하고 로그·관리자 표시 대상으로 남깁니다.
- **미결제 주문 정리**: `CREATED` 상태로 30분이 지난 주문은 예약 작업이 `CANCELLED`로 바꿉니다.

## 설정

- `TOSS_SECRET_KEY`: 서버 환경 변수 또는 `server/.env`(local 프로필, 버전 관리 제외). 없으면 결제 승인 API가 503 `PAYMENT_NOT_CONFIGURED`.
- 프론트 `VITE_TOSS_CLIENTKEY`, `VITE_TOSS_CUSTOMERKEY`는 기존 그대로.

## 서버 구현 시 보충한 내용 (서버 작업자 추가)

기존 계약과 충돌하지 않는 범위에서 구현하며 정한 세부 사항입니다. 프론트는 아래 코드도 처리해 주세요.

- **회원 없음**: quote·주문 생성에서 존재하지 않는 `memberId`는 404 `MEMBER_NOT_FOUND`.
- **재고 부족**: 같은 메뉴의 요청 수량 합계가 재고보다 많아도 409 `MENU_UNAVAILABLE`(`menuId` 포함). `detail`에 남은 수량을 적습니다.
- **필수 옵션**: `required` 옵션은 옵션 타입별 그룹입니다(예: SIZE의 레귤러/라지). 그룹마다 정확히 하나를 보내야 합니다. 없으면 `REQUIRED_OPTION_MISSING`(`menuId`, `optionType`), 둘 이상이면 `INVALID_OPTION`. 기본 선택(`default`) 옵션도 서버가 자동으로 넣지 않으므로 프론트가 보내야 합니다.
- **옵션 오류 속성**: `INVALID_OPTION`에는 `menuId`, `optionId`가 붙습니다. 같은 옵션을 한 줄에 두 번 보내도 `INVALID_OPTION`.
- **결제 금액 0원**: 포인트뿐 아니라 할인으로 0원이 되어도 바로 `PAID`입니다(`payment_method`는 `POINT` 또는 `FREE`).
- **휴대폰 번호**: 하이픈·공백은 서버가 지우고 검사합니다(`010-1234-5678` 허용).
- **취소**: 이미 `CANCELLED`인 주문을 다시 취소하면 200(변화 없음).
- **결제 승인 추가 오류**: 404 `ORDER_NOT_FOUND`, 503 `PAYMENT_NOT_CONFIGURED`, 400 `INSUFFICIENT_POINTS`(주문 후 포인트를 다른 곳에서 써서 잔액이 모자랄 때, 토스 호출 안 함). 이미 다른 `paymentKey`로 결제된 주문, `PAYMENT_FAILED`·`CANCELLED` 주문은 409 `ORDER_NOT_PAYABLE`(`status` 속성 포함). 결제 실패한 주문은 다시 결제하지 않고 새 주문을 만듭니다.
- **결제 실패 기록**: `CREATED`가 아닌 주문은 바꾸지 않고 현재 상태를 200으로 돌려줍니다. 없는 주문은 404 `ORDER_NOT_FOUND`. 사유는 `"[코드] 메시지"` 형태로 `failureReason`에 저장됩니다.
- **공통 오류**: 요청 형식 오류(JSON 파싱, 수량 범위 등)는 400 `VALIDATION_FAILED`이며 `errors: [{ "field", "message" }]`가 붙을 수 있습니다. 동시 수정 충돌은 409 `CONCURRENT_UPDATE`, 예상하지 못한 오류는 500 `INTERNAL_ERROR`.
- **주문번호**: `SD` + 영업일(`yyyyMMdd`, Asia/Seoul) + `-` + 6자리 픽업번호. 픽업번호는 영업일마다 1부터 다시 시작합니다.
- **포인트 규칙**: 옛 api의 "1,000원 단위 사용", "보유 3,000원 이상일 때만 사용" 제한은 옮기지 않았습니다(계약의 `INSUFFICIENT_POINTS` 조건만 적용). 적립은 결제 금액(`payableAmount`)의 5%(원 미만 버림), 유효기간 5년.
