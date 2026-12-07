# SALADAY 샐러드 키오스크

샐러드 매장용 셀프 주문 키오스크와 관리자 백오피스입니다.
교육 과정에서 팀으로 만들었던 프로젝트(api · admin · kiosk 3개 저장소)를 최신 스택으로 처음부터 다시 만든 리메이크 버전입니다. 목표는 기능 개수보다 **최신화 · 안정화 · 키오스크로서의 완성도**였습니다.

<p>
  <img src="docs/redesign-screenshots/01-start.jpg" width="32%" alt="시작 화면">
  <img src="docs/redesign-screenshots/02-menu.jpg" width="32%" alt="메뉴 화면">
  <img src="docs/redesign-screenshots/03-option-required-size.jpg" width="32%" alt="옵션 선택">
  <img src="docs/redesign-screenshots/08-order-confirm.jpg" width="32%" alt="주문 확인">
  <img src="docs/redesign-screenshots/09-toss-checkout.jpg" width="32%" alt="토스 결제">
  <img src="docs/redesign-screenshots/10-complete.jpg" width="32%" alt="주문 완료">
</p>

## 기능

**키오스크** (`front/`)
- 시작 화면 → 메뉴/카테고리 → 옵션(필수 사이즈 · 추가 토핑) → 장바구니 → 회원(휴대폰 번호) 또는 비회원 → 포인트 사용 → 주문 확인 → 토스페이먼츠 결제위젯 → 완료(픽업 번호)
- 키오스크 틀: 무입력 타임아웃과 초기화, 오류 · 오프라인 화면, 중복 결제 방지, 완료 후 자동 복귀, 터치 전용 UI 고정
- 품절 메뉴 표시, 이미지가 없을 때 기본 이미지

**서버** (`server/`)
- 가격 · 할인 · 포인트를 서버가 계산하고, 클라이언트가 보낸 금액은 믿지 않음
- 토스 결제 승인을 서버가 주도: 금액 대조, 멱등 처리(`Idempotency-Key`), HTTP 호출 동안 DB 트랜잭션을 잡지 않음
- 주문 상태 `CREATED → PAID → COMPLETED` (+ `PAYMENT_FAILED`, `CANCELLED`), 상태 전이는 서버만 수행
- 영업일별 픽업 번호, 미결제 주문 30분 후 자동 만료, 결제 시 포인트 5% 적립과 만료 처리

**관리자** (`/admin`, 서버 내장 Thymeleaf)
- 로그인(BCrypt), 관리자 계정 관리
- 메뉴 · 옵션 · 재고 관리, 이미지 업로드
- 주문 목록과 상태 변경, 토스 결제 취소를 통한 환불(포인트 · 재고 원복)
- 매출 통계, 할인 정책 편집, 회원 · 포인트 조정
- 결제 완료 시 실시간 새 주문 알림(SSE)

## 기술 스택

| 영역 | 사용 기술 |
| --- | --- |
| 서버 | Java 25, Spring Boot 4.2, Spring Security, Spring Data JPA (Hibernate 7), Flyway, Thymeleaf |
| DB | PostgreSQL 19 (Docker Compose) |
| 테스트 | JUnit 5, Testcontainers (PostgreSQL), 토스 API 로컬 스텁 |
| 키오스크 | React 19, Vite 7, Tailwind CSS 4, React Router 7, 토스페이먼츠 결제위젯 SDK v2 |

## 리메이크에서 바꾼 것

| 항목 | 기존 | 리메이크 |
| --- | --- | --- |
| 구성 | api(JPA) · admin(MyBatis) 2개 서버, NAS의 공용 MariaDB | Spring Boot 서버 1개 + PostgreSQL 1개 |
| 스키마 | `ddl-auto=update` | Flyway 마이그레이션 + `ddl-auto=validate` |
| 결제 | 클라이언트가 보낸 상태를 그대로 저장, 승인 전에 결제 완료 처리 | 서버가 토스 응답과 저장된 금액으로 판단 |
| 이미지 | FTP 업로드 | 서버 로컬 디스크, DB에는 상대 경로만 |
| 테스트 | 거의 없음 | 통합 · 단위 테스트 115개 |

자세한 결정 배경은 [docs/remake-plan.md](docs/remake-plan.md)에 있습니다.

## 실행하기

필요한 것: Docker Desktop, JDK 17 이상(Gradle이 Java 25를 자동으로 받습니다), Node.js 20 이상

**1. DB**
```powershell
docker compose up -d
```
PostgreSQL이 호스트 **5433** 포트로 열립니다. 바꾸려면 `DB_PORT` 환경 변수를 쓰세요.

**2. 서버** (http://localhost:8080)
```powershell
cd server
.\gradlew.bat bootRun --args='--spring.profiles.active=local'
```
- 첫 실행 때 Flyway가 스키마와 샘플 메뉴를 만듭니다.
- 관리자: http://localhost:8080/admin (local 프로필 기본 계정 `admin` / `admin`)
- 결제 승인을 테스트하려면 `server/.env`에 토스 **테스트** 시크릿 키를 넣으세요. 이 파일은 저장소에 올라가지 않습니다.
  ```
  TOSS_SECRET_KEY=test_gsk_...
  ```

**3. 키오스크** (http://127.0.0.1:5173)
```powershell
cd front
copy .env.example .env.local
npm ci
npx vite --host 127.0.0.1 --port 5173
```
`.env.local`에 토스 결제위젯 **테스트** 클라이언트 키(`test_gck_...`)와 고객 키(UUID)를 넣습니다. `VITE_` 변수는 브라우저에 그대로 노출되므로 시크릿 키는 절대 넣지 마세요.

**테스트**
```powershell
cd server
.\gradlew.bat build
```
통합 테스트는 Docker가 필요합니다. Docker가 없으면 건너뜁니다.

## 폴더 구조

```
server/   Spring Boot 서버 (키오스크 API /api/**, 관리자 /admin/**)
  src/main/java/com/saladay/
    common/   설정 · 보안 · 오류 처리
    domain/   엔티티 · 리포지토리
    kiosk/    메뉴 · 주문 · 결제 · 회원 API
    admin/    관리자 화면 · 통계
  src/main/resources/db/migration/   Flyway 마이그레이션
  uploads/menus/                     샘플 메뉴 이미지
front/    키오스크 프론트 (React)
docs/     계획 · API 계약 · 화면 스크린샷
compose.yaml   PostgreSQL
```

서버 내부 설계(패키지, 가격 규칙, 결제 흐름, 환경 변수)는 [server/README.md](server/README.md), API 계약은 [docs/api-contract-step2.md](docs/api-contract-step2.md)를 보세요.

## 참고

- 학습 · 포트폴리오용 프로젝트입니다. 결제는 토스페이먼츠 테스트 환경에서만 확인했습니다.
- 메뉴 사진은 AI로 생성한 이미지입니다. 프롬프트는 [docs/menu-image-prompts.md](docs/menu-image-prompts.md)에 있습니다.
- 프론트에서 쓰는 외부 아이콘 · 폰트의 라이선스는 [front/THIRD_PARTY_NOTICES.md](front/THIRD_PARTY_NOTICES.md)에 있습니다.
