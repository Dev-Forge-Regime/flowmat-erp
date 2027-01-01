# 벤치마킹: 작은 제조업체의 ERP

작성일: 2027-01-01

한국의 작은 제조업체에서 사장과 경리가 날마다 쓰는 일을 기준으로, 널리 쓰이는 ERP가 하는 일을 보고 다음에 만들 것을 정한다. 배울 것을 고르는 문서이고, 이름·화면·문구·코드를 베끼지 않는다.

## 본 방법과 한계

- 본 제품: SAP Business One, Microsoft Dynamics 365 Business Central, Odoo(문서 18~20판), 더존(WEHAGO Smart A 10, iCUBE), 이카운트. S/4HANA Cloud와 NetSuite는 이번에 보지 않았다. 대상이 작은 업체라 그에 가까운 셋을 골랐다.
- **원문을 열어 읽지 못했다.** 작업 환경의 네트워크에서 이 제품들의 사이트가 막혀 있었다. 아래 사실은 2027-01-01에 검색 도구가 각 공개 페이지에서 뽑아 준 요약으로 확인한 것이다. 링크는 그 요약의 출처다. 페이지와 한 문장씩 맞춰 본 것이 아니므로, 기능을 설계할 때 해당 페이지를 다시 읽는다.
- 가입, 체험판, 유료 서비스, 소스 열람은 하지 않았다. 직접 써 본 제품은 없다.
- 더존의 물류 기능은 회사 발표를 옮긴 기사가 출처다. 효과 수치는 검증되지 않아 적지 않는다. SAP Business One은 9.0~9.3판 문서가 섞여 있어 지금 판과 다를 수 있다.
- "지금 우리"는 FlowMat `dev` `bc9e614`의 코드와 `docs/status/CURRENT_CAPABILITIES.md`로 확인했다. 이 저장소에는 아직 코드가 없고 원본은 FlowMat이다.

## 그 제품들이 하는 일

번호는 아래 비교표에서 쓴다. 본 날짜는 모두 2027-01-01이다.

### SAP Business One

| # | 하는 일 | 출처 |
|---|---|---|
| S1 | 소요량 계획: 앞으로의 수요를 재고와 예정 공급에 견줘 추천을 만들고, 사람이 추천을 고쳐 실제 문서로 바꾼다 | [MRP 설명서 10.0](https://help.sap.com/doc/df83341c66ca42f492d7c5f611b042a8/10.0/en-US/How_to_Configure_and_Use_MRP_in_SAP_Business_One.pdf) |
| S2 | 발주 → 입고 → 매입 전표 → 지급을 앞 문서에서 옮겨 적어 잇는다. 운임·관세 같은 부대비용은 입고나 매입 전표에 따로 문서로 붙인다 | [구매 과정](https://learning.sap.com/courses/managing-logistics-in-sap-business-one/purchasing-items) |
| S3 | 조건(금액 등)에 걸린 문서는 초안으로 남고 단계 순서대로 승인한다 | [승인 절차](https://learning.sap.com/courses/implementing-sap-business-one/implementing-the-approval-processes-in-sap-business-one) |
| S4 | 독촉: 고객마다 독촉 조건과 단계를 두고, 마법사로 연체 고객을 골라 독촉장을 인쇄한다 | [Dunning](https://help.sap.com/docs/SAP_BUSINESS_ONE/68a2e87fb29941b5bf959a184d9c6727/451e9e6305694c2ce10000000a1553f6.html) |
| S5 | 기간 상태: 열림, 판매만 막음, 마감 중(권한자만), 잠금. 누가 언제 잠갔는지 남는다 | [기간 잠금](https://help.sap.com/docs/SAP_BUSINESS_ONE/68a2e87fb29941b5bf959a184d9c6727/4506daa5d8696c30e10000000a114a6b.html?version=9.3) |
| S6 | 피킹과 포장을 한 화면에서 관리하고, 위치 관리를 켜면 피킹 목록 마법사가 열린다 | [Pick and Pack](https://help.sap.com/docs/SAP_BUSINESS_ONE/68a2e87fb29941b5bf959a184d9c6727/452365c49e152b31e10000000a1553f7.html) |

### Microsoft Dynamics 365 Business Central

| # | 하는 일 | 출처 |
|---|---|---|
| B1 | 품목마다 재주문 방식(정량, 최대 재고, 주문별, 묶음별)을 두고 보충 제안을 만든다. 제안 줄은 사람이 고쳐 발주로 바꾼다 | [계획 기능](https://learn.microsoft.com/en-us/dynamics365/business-central/production-about-planning-functionality) |
| B2 | 미수: 거래 명세(statement), 단계가 있는 독촉장, 연체 이자 청구서. 연체 고객 전체의 독촉장을 한 번에 만든다 | [미수 회수](https://learn.microsoft.com/en-us/dynamics365/business-central/receivables-collect-outstanding-balances) |
| B3 | 납기 약속: 재고와 예정 공급에서 아직 잡히지 않은 양으로 보낼 수 있는 날(ATP), 없으면 새로 채워 보낼 수 있는 날(CTP)을 계산한다 | [Order promising](https://learn.microsoft.com/en-us/dynamics365/business-central/sales-how-to-calculate-order-promising-dates) |
| B4 | 자금 예측: 받을 돈과 열린 수주를 들어올 돈으로, 줄 돈과 열린 발주를 나갈 돈으로 보고 손으로 적은 수입·지출을 더한다 | [자금 흐름](https://learn.microsoft.com/en-us/dynamics365/business-central/finance-cash-flow-overview) |
| B5 | 재고 기간 마감: 원가 조정을 마치고 마이너스 재고가 없어야 닫힌다. 닫은 기간의 재고 가치는 바뀌지 않고, 다시 열 수 있다 | [재고 기간](https://learn.microsoft.com/en-us/dynamics365/business-central/finance-how-to-work-with-inventory-periods) |

### Odoo

| # | 하는 일 | 출처 |
|---|---|---|
| O1 | 재주문 규칙: 예상 재고가 최소 밑이면 자동으로 발주·생산을 만들거나, 보충 화면에 올려 사람이 양을 고쳐 주문한다 | [재주문 규칙](https://www.odoo.com/documentation/18.0/applications/inventory_and_mrp/inventory/warehouses_storage/replenishment/reordering_rules.html), [보충 화면](https://www.odoo.com/documentation/18.0/applications/inventory_and_mrp/inventory/warehouses_storage/replenishment/report.html) |
| O2 | 매입 전표를 주문한 양으로 낼지 받은 양으로 낼지 정하고, 발주·입고·전표를 맞춰 "지급해도 되는지"를 예·아니오·예외로 보인다. 어긋나도 막지는 않는다 | [전표 통제](https://www.odoo.com/documentation/18.0/applications/inventory_and_mrp/purchase/manage_deals/control_bills.html) |
| O3 | 연체 단계마다 메일·문자·편지나 담당자의 할 일을 만든다. 기한 전 알림도 된다. 통장을 먼저 맞추라고 안내한다 | [미수 후속](https://www.odoo.com/documentation/19.0/applications/finance/accounting/payments/follow_up.html) |
| O4 | 견적 요청을 메일로 보내고, 확인을 기다리는 것과 기한이 지난 것을 걸러 본다. 확정하면 발주가 된다 | [견적 요청](https://www.odoo.com/documentation/19.0/applications/inventory_and_mrp/purchase/manage_deals/rfq.html) |
| O5 | 부대비용을 같은 몫·수량·금액·무게·부피로 나눠 입고 원가에 더한다. 평균이나 선입선출 원가일 때만 된다 | [부대비용](https://www.odoo.com/documentation/19.0/applications/inventory_and_mrp/inventory/inventory_valuation/landed_costs.html) |

### 더존

| # | 하는 일 | 출처 |
|---|---|---|
| D1 | 입출고를 한 번 적으면 재고와 회계에 이어지고 전자세금계산서 발행까지 한 흐름이다(WEHAGO Smart A 10) | [더존 보도자료](https://www.douzone.com/media/media_room_read.jsp?id=3355), [택스워치 2026-08-27](https://www.taxwatch.co.kr/article/tax/2026/08/27/0002) |
| D2 | 첫 화면에 모자란 재고, 오늘 나갈 미처리 주문, 발행 안 한 세금계산서, 안 보낸 견적서, 처리 안 한 전표를 카드로 알리고, 누르면 그 일로 간다 | [이투데이](https://www.etoday.co.kr/news/view/2618911) |
| D3 | 재고 평가와 매출 이익에서 품목을 눌러 수불 내역까지 거슬러 본다 | [한국세정신문](https://www.taxtimes.co.kr/news/article.html?no=276562) |
| D4 | 작업지시, 자재 출고, 실적 등록에서 제품 매출과 수불부 마감까지 이어지는 제조 흐름(iCUBE) | [iCUBE](https://www.douzone.com/product/icube.jsp) |

### 이카운트

| # | 하는 일 | 출처 |
|---|---|---|
| E1 | 구매·판매·생산을 적으면 재고가 저절로 바뀌고, 생산은 BOM대로 자재를 뺀다 | [재고](https://www.ecount.com/us/ecount/product/inventory_overview), [생산](https://www.ecount.com/us/ecount/product/production_overview) |
| E2 | 발주 수량을 지금 재고, 들어올 것과 나갈 것, 안전재고로 계산한다. 수주·구매 요청·BOM 소요에서 발주서를 만들어 공급처에 메일로 보낸다 | [구매 담당](https://www.ecount.com/us/ecount/trial/good-erp-for-purchasing-managers) |
| E3 | 거래처별 채권·채무와 거래처 관리대장. 거래처에 정산 내역을 메일로 보낸다 | [정산 내역 메일](https://www.ecount.com/kr/ecount/service/faq-view?record_sid=7WCKLI7GIOQ1GLQ) |
| E4 | 국세청의 매입·매출 전자세금계산서를 불러와 장부와 견주고 빠진 것을 넣는다 | [홈택스 연동](https://www.ecount.com/kr/ecount/product/accounting_hometax-linkage) |
| E5 | 정한 날짜 앞의 자료는 고치거나 지우지 못하고 보기만 한다 | [자료 추적](https://www.ecount.com/us/ecount/product/erp_data-tracking) |

### 확인하지 못한 것

- 이카운트: 문자로 미수를 알리는 기능, 날짜 잠금이 재고 조정에도 걸리는지.
- 더존: Smart A 10의 생산 기능, iCUBE의 소요량 전개와 매출·매입 마감의 세부.
- SAP Business One: 거래 명세와 연령표의 세부.
- 모든 제품의 값과 계약 조건. 이 문서의 판단에 쓰지 않았다.

## 비교: 지금 우리, 가져올 것, 안 할 것

| 영역 | 그 제품들 | 지금 우리 | 가져올 것 | 안 할 것과 까닭 |
|---|---|---|---|---|
| 품목 | 재주문 방식을 품목에 둠(B1) | 품목·단위 환산·상태·CSV와 xlsx, 평소 공급처, 안전재고(위치별 포함) | — | 재주문 방식 네 가지. 안전재고 하나로 시작한 업체에 고를 것이 늘 뿐이다 |
| BOM | BOM대로 자재 차감(E1) | 승인·판·다단계·대체·선택·스크랩률 | — | 더 늘리지 않는다. 본 제품들에 견줘 모자란 점을 찾지 못했다 |
| 재고 | 피킹(S6), 수불까지 거슬러 보기(D3), 재고 기간 마감(B5, E5) | 원장·LOT·계보·위치·실사·피킹·수불·과거 시점 재고. 재고 날짜의 마감은 없다 | 품목별 날짜순 예상 재고 | 재고 마감은 원장 쓰기 경로를 바꾸므로 사람 승인 뒤에 따로 정한다 |
| 구매 | 수주·소요에서 발주(E2), 메일 발송(E2, O4), 삼자 대조(O2), 승인(S3) | 재주문 목록·작업지시 부족에서 발주 초안, 단계 승인, 입고·반품·크레딧, 늦은 발주, 인쇄. 수주에서 바로 발주는 없고 발주서를 보내지 못한다 | 수주에서 발주 초안, 발주서 메일 | 견적 요청을 따로 문서로 두기. 단가 이력 비교가 있고 작은 업체는 전화로 묻는다는 판단이다(파일럿에서 확인) |
| 거래처 | 관리대장과 정산 내역 보내기(E3, B2) | 고객·공급처 한 목록, 거래처 원장 화면·인쇄·CSV, 여신 한도 | 정산 내역 메일 | — |
| 수주 | 납기 약속(B3) | 견적 → 수주, 재고 예약, 생산 계획 제안, 여신 검사, 고객별 단가 | 보낼 수 있는 날 | 고객별 수량·기간 단가는 다른 작업에서 이미 만들고 있다 |
| 출하 | 피킹·포장(S6) | LOT·위치별 나눠 출하, 명세서, 반품, 보낼 수주 목록 | 오늘 나갈 것을 첫 화면에 | 포장 단위·송장 번호 연동. 택배사 연동은 계약이 든다 |
| 전표 | 입출고에서 발행까지(D1), 국세청 자료 대조(E4) | 출하·입고에서 전표, 마이너스 전표, 세금계산서 정보 CSV, 분개 CSV, 전표 없는 입고 | 전표 없는 출하를 첫 화면에 | 세금계산서 발행 대행과 국세청 수집은 유료 연동이라 적어만 둔다 |
| 수금 | 단계별 독촉(S4, B2, O3) | 입금·배분·미수 연령·통장 가져오기·대손·환불. 독촉 기록은 없다 | 연체 고객 목록과 독촉 기록, 미수 안내서 인쇄 | 연체 이자 청구. 거래 관행과 계약에 달려 저절로 매기면 분쟁이 된다. 문자는 유료라 뺀다 |
| 지급 | 지급해도 되는지 보이기(O2), 자금 예측(B4) | 매입 전표·지급·상계·미지급 연령·통장 출금·공급처 합계 대조 | 자금 예정표 | 은행 이체 실행. 오픈뱅킹 계약이 든다 |
| 마감 | 기간 상태(S5), 날짜 잠금(E5) | 월 마감(돈의 문서만), 미리보기, 풀기 기록 | — | 총계정원장·결산·세무 신고. FlowMat ADR-050 결정 4대로 회계 프로그램에 넘긴다 |
| 원가 | 부대비용을 입고 원가에(O5, S2) | 품목 단가와 실행 원가로 손익. 부대비용은 없다 | 부대비용을 손익에만 먼저 | 평균·선입선출 재고 평가. 원장의 금액 규칙이 바뀌므로 따로 승인받는다 |
| 첫 화면 | 할 일을 카드로(D2) | 한눈에 보기: 이번 달 금액과 건수 중심 | 오늘 할 일 | 추측으로 만든 알림. 규칙으로 셀 수 있는 것만 보인다 |

## 만들 순서

고른 기준: (1) 사장이나 경리가 날마다 여는가, (2) 지금 있는 자료만으로 되는가, (3) 원장을 건드리지 않는가. 앞의 둘은 표를 새로 만들지 않는 읽기 기능으로 본다. 각 기능은 시작할 때 FlowMat에 ADR을 쓰고 그때 범위를 확정한다.

| 순서 | 기능 | 누가, 언제 | 끝난 기준 | 저장 |
|---|---|---|---|---|
| 1 | **오늘 할 일** | 경리와 사장, 아침마다 | 오늘까지 나갈 수주, 전표 없는 출하, 기한 지난 미수, 이번 주에 줄 돈, 늦은 발주, 안전재고 미달을 건수와 금액으로 보이고 누르면 그 목록이 걸러져 열린다 | 읽기만 |
| 2 | **자금 예정표** | 사장, 주마다. 경리, 지급 전 | 주별로 들어올 돈과 나갈 돈, 기한 지난 것은 따로. 전표는 잔액으로, 전표 없는 수주·발주는 어림으로 나눠 보인다. 전표가 된 몫을 두 번 세지 않는다 | 읽기만(통장 잔액은 화면에서 적음) |
| 3 | **연체 독촉 기록과 미수 안내서** | 경리, 주마다 | 연체 고객마다 마지막 독촉일·약속한 날·메모를 남기고, 약속한 날이 지난 것을 1번에 올린다. 안내서를 인쇄한다 | 새 표(더하기만) |
| 4 | **예상 재고와 보낼 수 있는 날** | 수주를 받을 때 | 품목의 재고, 들어올 발주, 나갈 수주를 날짜순으로 쌓아 모자라는 날과 보낼 수 있는 가장 이른 날을 보인다. 날짜 없는 공급은 약속에 쓰지 않는다 | 읽기만 |
| 5 | **수주에서 발주** | 사 와서 파는 품목, 수주 확정 뒤 | 수주의 모자란 줄을 골라 평소 공급처별 발주 초안을 만든다. 같은 요청을 다시 보내도 한 번이다 | 발주 줄이 수주 줄을 가리키는 값(더하기만) |
| 6 | **발주서·정산 내역 메일** | 경리, 발주와 월말에 | 사람이 받는 곳과 내용을 확인하고 보낸다. 보낸 때·사람·받는 곳이 남고 실패가 보인다. 메일 설정이 없으면 단추 대신 까닭이 보인다 | 새 표(더하기만) |
| 7 | **매입 부대비용** | 경리, 수입이나 운임이 있을 때 | 부대비용을 입고 줄에 수량이나 금액으로 나눠 적고 수주 손익에 더한다. 재고 원장의 금액은 바꾸지 않는다 | 새 표(더하기만) |

적어만 두는 것(돈이나 계약이 든다): 세금계산서 발행 대행, 홈택스 자료 수집, 오픈뱅킹, 카드 매입 수집, 택배사 연동, 문자.

사람 승인이 먼저인 것: 재고 기간 마감, 평균·선입선출 재고 평가.

## 다시 볼 때

- 파일럿 업체가 정해지면 그 업체의 하루 일로 순서를 다시 본다. 지금 순서는 공개 자료로 한 판단이고 사용자에게 확인한 것이 아니다.
- 사이트를 열 수 있는 환경에서 위 링크를 원문과 맞춰 보고 날짜를 고친다.
