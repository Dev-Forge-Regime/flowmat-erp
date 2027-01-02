# 벤치마킹: 작은 제조업체의 ERP

작성일: 2027-01-01

한국의 작은 제조업체에서 사장과 경리가 날마다 쓰는 일을 기준으로, 널리 쓰이는 ERP가 하는 일을 보고 다음에 만들 것을 정한다. 배울 것을 고르는 문서이고, 이름·화면·문구·코드를 베끼지 않는다.

## 본 방법과 한계

- 본 제품: SAP Business One, Microsoft Dynamics 365 Business Central, Odoo(문서 18~20판), 더존(WEHAGO Smart A 10, iCUBE), 이카운트. S/4HANA Cloud는 보지 않았다. 대상이 작은 업체라 그에 가까운 것을 골랐다. NetSuite는 다음 다섯을 고를 때 줄별 날짜 하나만 보았다.
- **원문을 열어 읽지 못했다.** 작업 환경의 네트워크에서 이 제품들의 사이트가 막혀 있었다. 아래 사실은 2027-01-01에 검색 도구가 각 공개 페이지에서 뽑아 준 요약으로 확인한 것이다. 링크는 그 요약의 출처다. 페이지와 한 문장씩 맞춰 본 것이 아니므로, 기능을 설계할 때 해당 페이지를 다시 읽는다.
- "다음 다섯"의 근거로 더한 줄(S7~S10, B6~B7, O6, N1, E6~E10)도 같은 날 같은 방법, 곧 검색이 돌려준 요약으로만 확인했다.
- "그다음 다섯"의 근거로 더한 줄(S11, B8~B10, O7, E11~E14)은 2027-01-02에 같은 방법으로 확인했다. 원문은 열지 않았다. E11과 E12는 요약이 교재라고만 해서, 검색 결과에 함께 나온 교재를 적었다.
- 가입, 체험판, 유료 서비스, 소스 열람은 하지 않았다. 직접 써 본 제품은 없다.
- 더존의 물류 기능은 회사 발표를 옮긴 기사가 출처다. 효과 수치는 검증되지 않아 적지 않는다. SAP Business One은 9.0~9.3판 문서가 섞여 있어 지금 판과 다를 수 있다.
- 비교표의 "지금 우리"는 비교를 시작할 때의 모습이다. FlowMat `dev` `bc9e614`의 코드와 `docs/status/CURRENT_CAPABILITIES.md`로 확인했다. 그 뒤 만든 것은 "만든 것"에 있다. "다음 다섯"은 `dev` `6a3eb87`의 같은 문서, API 문서, 코드로 다시 확인했다. 이 저장소에는 아직 코드가 없고 원본은 FlowMat이다. "그다음 다섯"은 FlowMat `dev` `8754565`의 코드로 확인했다.

## 그 제품들이 하는 일

번호는 아래 비교표에서 쓴다. 본 날짜는 따로 적지 않으면 2027-01-01이다.

### SAP Business One

| # | 하는 일 | 출처 |
|---|---|---|
| S1 | 소요량 계획: 앞으로의 수요를 재고와 예정 공급에 견줘 추천을 만들고, 사람이 추천을 고쳐 실제 문서로 바꾼다 | [MRP 설명서 10.0](https://help.sap.com/doc/df83341c66ca42f492d7c5f611b042a8/10.0/en-US/How_to_Configure_and_Use_MRP_in_SAP_Business_One.pdf) |
| S2 | 발주 → 입고 → 매입 전표 → 지급을 앞 문서에서 옮겨 적어 잇는다. 운임·관세 같은 부대비용은 입고나 매입 전표에 따로 문서로 붙인다 | [구매 과정](https://learning.sap.com/courses/managing-logistics-in-sap-business-one/purchasing-items) |
| S3 | 조건(금액 등)에 걸린 문서는 초안으로 남고 단계 순서대로 승인한다 | [승인 절차](https://learning.sap.com/courses/implementing-sap-business-one/implementing-the-approval-processes-in-sap-business-one) |
| S4 | 독촉: 고객마다 독촉 조건과 단계를 두고, 마법사로 연체 고객을 골라 독촉장을 인쇄한다 | [Dunning](https://help.sap.com/docs/SAP_BUSINESS_ONE/68a2e87fb29941b5bf959a184d9c6727/451e9e6305694c2ce10000000a1553f6.html) |
| S5 | 기간 상태: 열림, 판매만 막음, 마감 중(권한자만), 잠금. 누가 언제 잠갔는지 남는다 | [기간 잠금](https://help.sap.com/docs/SAP_BUSINESS_ONE/68a2e87fb29941b5bf959a184d9c6727/4506daa5d8696c30e10000000a114a6b.html?version=9.3) |
| S6 | 피킹과 포장을 한 화면에서 관리하고, 위치 관리를 켜면 피킹 목록 마법사가 열린다 | [Pick and Pack](https://help.sap.com/docs/SAP_BUSINESS_ONE/68a2e87fb29941b5bf959a184d9c6727/452365c49e152b31e10000000a1553f7.html) |
| S7 | 거래처마다 그 거래처가 쓰는 품번을 품목에 적어 두고, 문서와 인쇄물에 우리 품번 대신 보일 수 있다 | [품목 탭](https://help.sap.com/saphelp_sbo900/helpdata/EN/45/22c7ad73c80108e10000000a114a6b/content.htm), [사용자 글](https://blogs.sap.com/2021/03/14/when-one-item-has-multiple-codes/) |
| S8 | 단가를 적는 칸에서 그 거래처와 품목의 지난 단가를 연다. 처음에는 마지막 열 건이다 | [Last Prices(공식 블로그 모음)](https://community.sap.com/t5/enterprise-resource-planning-blog-posts-by-sap/last-prices-report-at-a-glance/ba-p/13412264) |
| S9 | 지난 수주를 열어 복제해 새 수주로 쓴다 | [사용자 답변](https://answers.sap.com/questions/478471/sap-b1-previous-order-details.html) |
| S10 | 판매 분석: 고객별, 품목별, 품목과 고객을 겹친 합계를 보고 고객 범위로 거른다 | [품목 탭](https://help.sap.com/docs/SAP_BUSINESS_ONE/68a2e87fb29941b5bf959a184d9c6727/4dc5c2de28254d0682c2981524d8280f.html), [고객 탭](https://help.sap.com/docs/SAP_BUSINESS_ONE/68a2e87fb29941b5bf959a184d9c6727/44fd947793202463e10000000a1553f7.html) |
| S11 | 옮겨 올 때 거래처의 처음 잔액을 넣는다. 남은 전표를 하나씩 들여오는 길과, 한 화면에서 여러 거래처의 잔액을 적는 길이 있다. 전표는 재고가 움직이지 않는 종류로 넣으라고 하고, 연령을 보려면 기한이 있어야 한다(2027-01-02) | [거래처 처음 잔액](https://help.sap.com/docs/r/25bde9551224405e84e69c760e272e89/9.3/en-US/74e32f5598a43f6ae10000000a44176d.html), [교육 자료](https://help.sap.com/doc/saphelpiis_hc_b1_image_repository_consultant_training_basic_b1_90_tb1200_04_05_pdf/9.0/en-US/B1_90_TB1200_04_05.pdf) |

### Microsoft Dynamics 365 Business Central

| # | 하는 일 | 출처 |
|---|---|---|
| B1 | 품목마다 재주문 방식(정량, 최대 재고, 주문별, 묶음별)을 두고 보충 제안을 만든다. 제안 줄은 사람이 고쳐 발주로 바꾼다 | [계획 기능](https://learn.microsoft.com/en-us/dynamics365/business-central/production-about-planning-functionality) |
| B2 | 미수: 거래 명세(statement), 단계가 있는 독촉장, 연체 이자 청구서. 연체 고객 전체의 독촉장을 한 번에 만든다 | [미수 회수](https://learn.microsoft.com/en-us/dynamics365/business-central/receivables-collect-outstanding-balances) |
| B3 | 납기 약속: 재고와 예정 공급에서 아직 잡히지 않은 양으로 보낼 수 있는 날(ATP), 없으면 새로 채워 보낼 수 있는 날(CTP)을 계산한다 | [Order promising](https://learn.microsoft.com/en-us/dynamics365/business-central/sales-how-to-calculate-order-promising-dates) |
| B4 | 자금 예측: 받을 돈과 열린 수주를 들어올 돈으로, 줄 돈과 열린 발주를 나갈 돈으로 보고 손으로 적은 수입·지출을 더한다 | [자금 흐름](https://learn.microsoft.com/en-us/dynamics365/business-central/finance-cash-flow-overview) |
| B5 | 재고 기간 마감: 원가 조정을 마치고 마이너스 재고가 없어야 닫힌다. 닫은 기간의 재고 가치는 바뀌지 않고, 다시 열 수 있다 | [재고 기간](https://learn.microsoft.com/en-us/dynamics365/business-central/finance-how-to-work-with-inventory-periods) |
| B6 | 우리 품번과 고객의 품번을 짝지어 두고, 수주 줄에서 고객 품번을 고르면 고객의 이름과 단위가 들어온다. 출하 기록에도 남는다 | [품목 참조](https://learn.microsoft.com/en-us/dynamics365/business-central/inventory-how-use-item-cross-refs), [출하 줄](https://learn.microsoft.com/en-us/dynamics365/business-central/application/base-application/table/microsoft.sales.history.sales-shipment-line) |
| B7 | 수주 줄마다 고객이 바라는 날과 우리가 약속한 날을 따로 둔다 | [수주 줄](https://learn.microsoft.com/en-us/dynamics365/business-central/application/base-application/table/microsoft.sales.document.sales-line) |
| B8 | 아직 청구하지 않은 출하를 고객마다 한 전표로 모은다. 전표 날짜를 한 번 정하고 여러 고객을 함께 돌린다(2027-01-02) | [출하 묶기](https://learn.microsoft.com/en-us/dynamics365/business-central/sales-how-to-combine-shipments-on-a-single-invoice) |
| B9 | 엑셀에서 복사한 줄을 문서의 줄에 붙여 넣는다. 열이 똑같이 맞아야 하고, 틀린 값이 있으면 거기서 멈춘다(2027-01-02) | [복사와 붙여 넣기](https://learn.microsoft.com/en-us/dynamics365/business-central/faq-copy-paste) |
| B10 | 지금 단가에 비율을 곱한 새 단가를 시작하는 날과 함께 제안하고, 사람이 본 다음 반영한다(2027-01-02) | [판매 단가](https://learn.microsoft.com/en-us/dynamics365/business-central/sales-how-record-sales-price-discount-payment-agreements), [단가 제안](https://learn.microsoft.com/en-us/dynamics365/business-central/application/base-application/report/microsoft.sales.pricing.suggest-sales-price-on-wksh.) |

### Odoo

| # | 하는 일 | 출처 |
|---|---|---|
| O1 | 재주문 규칙: 예상 재고가 최소 밑이면 자동으로 발주·생산을 만들거나, 보충 화면에 올려 사람이 양을 고쳐 주문한다 | [재주문 규칙](https://www.odoo.com/documentation/18.0/applications/inventory_and_mrp/inventory/warehouses_storage/replenishment/reordering_rules.html), [보충 화면](https://www.odoo.com/documentation/18.0/applications/inventory_and_mrp/inventory/warehouses_storage/replenishment/report.html) |
| O2 | 매입 전표를 주문한 양으로 낼지 받은 양으로 낼지 정하고, 발주·입고·전표를 맞춰 "지급해도 되는지"를 예·아니오·예외로 보인다. 어긋나도 막지는 않는다 | [전표 통제](https://www.odoo.com/documentation/18.0/applications/inventory_and_mrp/purchase/manage_deals/control_bills.html) |
| O3 | 연체 단계마다 메일·문자·편지나 담당자의 할 일을 만든다. 기한 전 알림도 된다. 통장을 먼저 맞추라고 안내한다 | [미수 후속](https://www.odoo.com/documentation/19.0/applications/finance/accounting/payments/follow_up.html) |
| O4 | 견적 요청을 메일로 보내고, 확인을 기다리는 것과 기한이 지난 것을 걸러 본다. 확정하면 발주가 된다 | [견적 요청](https://www.odoo.com/documentation/19.0/applications/inventory_and_mrp/purchase/manage_deals/rfq.html) |
| O5 | 부대비용을 같은 몫·수량·금액·무게·부피로 나눠 입고 원가에 더한다. 평균이나 선입선출 원가일 때만 된다 | [부대비용](https://www.odoo.com/documentation/19.0/applications/inventory_and_mrp/inventory/inventory_valuation/landed_costs.html) |
| O6 | 구매 분석: 공급처·품목으로 묶어 금액과 걸린 날을 표와 그림으로 본다 | [구매 분석](https://www.odoo.com/documentation/18.0/applications/inventory_and_mrp/purchase/advanced/analyze.html) |
| O7 | 공급처 단가표를 xlsx나 CSV로 한꺼번에 들여온다. 내보낸 파일을 본으로 쓴다(2027-01-02) | [공급처 단가표](https://www.odoo.com/documentation/19.0/applications/inventory_and_mrp/purchase/products/pricelist.html) |

### NetSuite

| # | 하는 일 | 출처 |
|---|---|---|
| N1 | 수주 줄마다 보낼 것으로 보는 날을 적고 수요 계획이 그 날을 쓴다 | [수주에 품목 넣기](https://docs.oracle.com/en/cloud/saas/netsuite/ns-online-help/section_4588373194.html) |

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
| E6 | 판매를 적을 때 그 거래처와 품목에 마지막으로 쓴 단가가 들어오게 할 수 있다 | [최근 단가](https://www.ecount.com/kr/ecount/service/faq-view?record_sid=7WCMT9DA28P3QT1) |
| E7 | 거래처와 기간을 골라 무엇을 얼마나 얼마에 팔았는지 보고, 품목별로도 본다 | [한 달 매출 내역](https://www.ecount.com/kr/ecount/service/faq-view?record_sid=7WCNQL92C3Q1GSS), [품목별 매출](https://www.ecount.com/kr/ecount/service/faq-view?record_sid=7WCSALUJ32K1GHS) |
| E8 | 아직 안 나간 수주를 따로 보고, 수주 현황을 품목별 납기로 찾는다 | [미처리 수주](https://www.ecount.com/us/service/system-upgrade-view/erp_outstanding-sales-order-status-menu-criteria-change), [검색 개선](https://www.ecount.com/us/service/system-upgrade-view/inverntory_customerportal-search-upgrade) |
| E9 | 나간 돈을 지출결의서로 적는다. 돈이 나간 계좌, 계정, 거래처, 금액을 쓴다 | [지출결의서](https://www.ecount.com/kr/ecount/service/faq-view?record_sid=7WCFTD9SQ8A1G1W) |
| E10 | 자금일보에서 기간 동안 계좌마다 늘고 준 돈과 잔액을 보고, 누르면 입출금 내역이 열린다 | [잔액 조회](https://www.ecount.com/kr/ecount/service/faq-view?record_sid=7WCQKIIBQP43QAJ), [초급 교재](https://download.ecount.com/doc_Ecount_Edu_beginner.pdf?ver=2023112802) |
| E11 | 기간을 골라 거래처마다 판매 합계를 보고, 고른 거래처의 매출 전표를 한꺼번에 만든다. 월합계 세금계산서가 대표 쓰임이다(2027-01-02) | [초급 교재](https://download.ecount.com/doc_Ecount_Edu_beginner.pdf?ver=2023112802) |
| E12 | 쓰기 전의 잔액을 계정과 거래처마다 실제 잔액으로 맞춰 적는다. 자료 올리기도 있다(2027-01-02) | [초급 교재](https://download.ecount.com/doc_Ecount_Edu_beginner.pdf?ver=2023112802) |
| E13 | 품목 단가와 거래처별 단가를 엑셀로 올리고 고친다(2027-01-02) | [단가 관리](https://www.ecount.com/us/ecount/product/inventory_price-management/), [엑셀로 옮기기](https://www.ecount.com/us/ecount/product/erp_migration) |
| E14 | 거래처마다 정한 비율을 모든 품목의 단가에 곱한다. 단가를 바꿔도 이미 적은 전표는 그대로다(2027-01-02) | [단가 적용 순서](https://www.ecount.com/kr/ecount/service/faq-view?record_sid=7WCN4NJP4UF3Q7T) |

### 확인하지 못한 것

- 이카운트: 문자로 미수를 알리는 기능, 날짜 잠금이 재고 조정에도 걸리는지, 거래처 품번, 전표 복사, 외주 가공과 어음의 메뉴. 거래처 잔액을 엑셀로 올리는 양식과 차례.
- 더존: Smart A 10의 생산 기능, iCUBE의 소요량 전개와 매출·매입 마감의 세부, 자금일보와 매출 현황.
- SAP Business One: 거래 명세와 연령표의 세부. 출하를 모아 전표를 만드는 마법사.
- Odoo: 견적 복제, 회사 경비, 고객 품번의 공식 문서. NetSuite: 수주 복사, 고객 품번, 판매 보고서. Odoo의 고객 단가표 들여오기와 여러 고객의 거래 명세 보내기.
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

## 만든 것

2027-01-01에 정한 일곱 가지(1~7)와 "다음 다섯"(8~12)을 FlowMat에 만들었다. 2027-01-02에 모두 FlowMat `main`에 들어갔다. 배포는 하지 않았다. ADR과 PR 번호는 FlowMat의 것이다.

| 차례 | 만든 것 | 까닭 | ADR | PR |
|---|---|---|---|---|
| 1 | 오늘 할 일 | 아침마다 무엇부터 손댈지 한곳에서 안다 | 111 | #560 |
| 2 | 자금 예정표 | 통장이 모자랄 주를 미리 안다 | 112 | #564 |
| 3 | 연체 독촉 기록과 미수 안내서 | 누구에게 언제 무엇을 약속받았는지 남는다 | 113 | #567 |
| 4 | 예상 재고와 보낼 수 있는 날 | 전화로 납기를 물을 때 바로 답한다 | 114 | #571 |
| 5 | 수주에서 발주 | 사 와서 파는 품목을 두 번 적지 않는다 | 115 | #572 |
| 6 | 발주서 인쇄 | 공급처에 줄 종이나 PDF가 있어야 한다. 정산 내역 인쇄는 전부터 있었다(ADR-099) | 116 | #573 |
| 7 | 매입 부대비용을 손익에 | 운임과 관세를 뺀 이익을 본다. 재고 원장의 금액은 그대로다 | 117 | #574 |
| 8 | 지난 수주 다시 쓰기와 지난 단가 | 되풀이되는 주문을 빈 칸에서 적지 않는다 | 118 | #575 |
| 9 | 고객 품번 | 고객이 부르는 품번으로 품목을 찾고 인쇄물에 함께 적는다 | 119 | #577 |
| 10 | 줄마다 다른 납기, 확정 뒤 납기 바꾸기 | 나눠 보내는 주문의 날짜를 맞게 적고, 바꾼 까닭이 남는다 | 120 | #578 |
| 11 | 매출·매입 현황 | 어느 거래처에 무엇을 얼마나 팔고 샀는지 앞 기간과 견준다 | 121 | #579 |
| 12 | 회사 경비와 입출금장 | 전표 없이 나간 돈까지 하루하루 모아 본다 | 122 | #580 |

6번에서 메일은 만들지 않았다. 누가 어느 주소로 바깥에 보낼 수 있는지는 소유자가 정할 일이다.

## 다음 다섯

> 다섯 가지 모두 만들었다("만든 것" 8~12). 고른 까닭과 끝난 기준을 남겨 둔다. "지금 우리"는 만들기 전의 모습이다.

고른 기준은 그대로다: (1) 날마다 쓰는가, (2) 지금 있는 자료로 되는가, (3) 재고 원장을 건드리지 않는가. 이번에는 "이 ERP들을 날마다 쓰던 사람이 우리 것으로 옮기면 무엇을 가장 자주 아쉬워할까"로 줄을 세웠다. 얼마나 자주인지는 우리 판단이고, 파일럿에서 확인한다.

| 차례 | 기능 | 누가, 얼마나 자주 | 지금 우리 | 끝난 기준 | 저장 | 근거 |
|---|---|---|---|---|---|---|
| 1 | **지난 수주 다시 쓰기와 지난 단가** | 수주를 적는 사람, 하루 몇 번 | 수주를 늘 빈 칸에서 적는다. 정한 단가는 들어오지만 지난번에 얼마에 팔았는지는 수주를 하나씩 열어야 안다 | 지난 수주에서 새 견적을 연다. 품목과 수량은 옮기고, 날짜와 고객 발주 번호는 비우고, 단가는 지금 단가표로 다시 채운다. 줄마다 그 고객에게 판 지난 단가를 날짜와 함께 보인다 | 읽기만(새 견적은 있던 명령으로 만든다) | S8, S9, E6 |
| 2 | **고객 품번** | 수주, 출하, 전표마다 | 공급처의 품번은 적지만 고객의 품번은 적을 곳이 없다 | 고객과 품목마다 고객의 품번과 품명을 적는다. 수주에서 고객 품번으로 품목을 찾고, 거래명세서와 매출 전표 인쇄에 우리 품번과 나란히 보인다. 적지 않았으면 지금과 같다 | 새 표(더하기만) | S7, B6 |
| 3 | **줄마다 다른 납기, 확정 뒤 납기 바꾸기** | 수주마다, 고객이 날짜를 바꿀 때마다 | 납기가 수주에 하나뿐이다. 발주는 줄마다 예정일이 있고 주문 뒤에도 바꾼다 | 수주 줄에 납기를 적고, 비우면 수주의 납기를 쓴다. 확정한 뒤에도 까닭과 함께 바꾸고 기록이 남는다. 오늘 할 일, 보낼 수주, 예상 재고, 자금 예정표가 줄의 날짜를 쓴다 | 줄의 새 칸과 기록 표(더하기만) | B7, N1, E8 |
| 4 | **매출·매입 현황** | 사장, 날마다나 주마다. 경리, 월말 | 한눈에 보기에 월 합계와 여섯 달 그림이 있다. 어느 거래처에 무엇을 얼마나 팔았는지는 모아 볼 수 없다 | 기간을 골라 거래처별, 품목별, 거래처와 품목별로 수량과 공급가액을 보고 앞 기간과 견준다. 반품과 마이너스 전표를 뺀다. 누르면 그 전표가 나오고 CSV로 받는다 | 읽기만 | S10, O6, E7 |
| 5 | **회사 경비와 입출금장** | 경리, 날마다 | 전표가 없는 돈(임차료, 전기, 급여, 카드 값)을 적을 곳이 없다. 자금 예정표에도 빠진다(ADR-112의 한계) | 경비를 날짜, 분류, 금액, 낸 방법으로 적고 달마다 나가는 것은 예정으로 적는다. 하루하루 들어온 돈과 나간 돈을 입금, 지급, 환불, 경비에서 모아 보인다. 예정은 자금 예정표에 들어간다. 월 마감한 달은 바꾸지 못한다 | 새 표(더하기만) | E9, E10 |

분개, 계정과목, 시산표는 5번에 넣지 않는다. 경비의 분류는 사람이 고르는 이름일 뿐이고, 장부는 회계 프로그램에 넘긴다(FlowMat ADR-050 결정 4).

### 살펴보고 뺀 것

| 것 | 까닭 |
|---|---|
| 외주 가공과 사급 자재 | 한국 제조업체에 흔하고 없으면 크게 아쉽다. 그러나 외주처에 있는 재고의 이동과 차감이 원장 쓰기라 기준 (3)에 걸린다. 따로 승인받는다 |
| 받을어음과 지급어음 | 만기, 할인, 배서, 부도마다 채권이 되살아나는 규칙이 있어 먼저 회계 담당자와 정해야 한다. 어음을 쓰는 업체인지도 파일럿에서 묻는다 |
| 문서에 파일 붙이기 | 날마다 쓰지는 않는다. 저장 공간과 보관 기간을 먼저 정해야 한다 |
| 모든 문서를 한 번에 찾기 | 수주, 발주, 전표의 목록마다 찾기가 있다. 문서가 많아진 뒤에 다시 본다 |

### 적어만 두는 것(Proposed)

- 돈이나 계약이 든다: 세금계산서 발행 대행, 홈택스 자료 수집, 오픈뱅킹, 카드 매입 수집, 택배사 연동, 문자.
- 소유자가 먼저 정한다: 메일로 발주서와 정산 내역 보내기(누가, 어느 주소로).
- 사람 승인이 먼저다: 재고 기간 마감, 평균·선입선출 재고 평가, 외주처 재고.
- 만들지 않는다: 총계정원장.

## 그다음 다섯

작성일: 2027-01-02. 아직 만들지 않았다.

기준 셋은 그대로다. 이번 질문은 "이카운트, 더존, Odoo, SAP Business One, Business Central을 쓰던 회사가 이번 달에 우리 것으로 옮긴다. 첫 달과 달마다 월말에 무엇이 막거나 시간을 가장 많이 쓰게 할까"다. 얼마나 자주인지는 우리 판단이고, 파일럿에서 확인한다.

| 차례 | 기능 | 누가, 얼마나 자주 | 지금 우리(확인한 코드) | 끝난 기준 | 저장 | 근거 |
|---|---|---|---|---|---|---|
| 1 | **월말 한 번에: 매출 전표와 거래 명세** | 경리, 달마다 고객 수만큼 | 고객을 하나 골라 출하를 하나씩 체크해 전표를 낸다(`BillingRoute.tsx`, `SalesInvoiceService.issue`). 거래처 원장도 한 곳씩 열어 인쇄한다(`PartnerLedgerRoute.tsx`) | 달을 고르면 전표 없는 출하가 고객마다 한 줄로 보이고, 못 내는 고객은 까닭이 보인다. 고른 고객의 전표를 한 번에 낸다. 고객마다 냈는지, 왜 안 냈는지 답한다. 두 사람이 함께 눌러도 출하 하나는 전표 하나다. 거래가 있거나 잔액이 있는 고객의 거래 명세를 이어서 인쇄한다 | 있던 전표. 다시 보내도 한 번인 표시만 더한다 | B8, E11, E3 |
| 2 | **처음 잔액** | 경리, 옮기는 달에 한 번. 그러나 없으면 시작하지 못한다 | 재고의 처음 수량은 시트로 넣는다(`StockImportService`). 받을 돈과 줄 돈은 넣을 길이 없다. 전표는 출하나 입고가 있어야 나온다(`SalesInvoiceService`, `PurchaseInvoiceService`) | 고객과 공급처마다 옮기기 전의 잔액을 기준일, 기한과 함께 적거나 시트로 올린다. 먼저 보고 저장한다. 미수·미지급, 연령, 원장, 여신, 입금·지급의 배분에 들어간다. 매출·매입 현황, 세금계산서 정보, 재고에는 들어가지 않는다 | 더하기만 | S11, E12 |
| 3 | **줄 붙여 넣기** | 수주와 발주를 적는 사람, 하루 몇 번 | 줄마다 품목을 목록에서 고르고 수량을 친다(`SalesOrdersRoute.tsx`, 구매 화면). 여러 줄을 붙이는 자리가 없다 | 시트에서 품번(고객 품번도), 수량, 단가, 납기를 복사해 견적과 발주의 줄에 붙인다. 못 찾은 줄은 까닭과 함께 남고 나머지는 들어온다. 저장 전에 고친다. 마우스 없이 줄을 더하고 옮겨 다닌다 | 없음(화면만) | B9 |
| 4 | **단가표와 품번을 시트로** | 경리, 옮기는 달과 단가표를 새로 받을 때 | 품목, 거래처, 재고, BOM은 시트로 올린다. 고객별 단가, 고객 품번, 공급처 품목(단가와 납기)은 하나씩 적는다(`SalesPriceController`, `CustomerItemCodeController`, `SupplierItemController`) | 세 가지를 xlsx나 CSV로 올린다. 먼저 검사하고, 바뀌는 줄의 지금 값과 새 값을 나란히 보인다. 내보낸 파일을 다시 올리면 바뀌는 것이 없다 | 있던 표 | O7, E13 |
| 5 | **단가 한꺼번에 바꾸기** | 사장이나 경리, 재료값이 바뀔 때. 한 해 몇 번, 한 번에 수백 줄 | 고객과 품목마다 하나씩 고친다(`PriceListPanel.tsx`). 단가에 시작하는 날이 있는 것은 수량·기간 단가뿐이다(`SalesPriceTier`) | 고객이나 품목 묶음을 골라 비율이나 금액으로 올리고 내린다. 끝수를 어떻게 자를지 고른다. 줄마다 지금과 새 단가를 보고 뺄 줄을 뺀다. 정한 날부터 바뀌게 할 수 있다. 이미 적은 견적과 수주는 그대로다. 그사이 누가 고친 줄은 건너뛰고 알린다 | 기간 단가의 있던 표, 모자라면 더하기만 | B10, E14 |

1번의 거래 명세는 인쇄와 PDF까지다. 메일로 보내는 것은 소유자가 정할 일에 그대로 둔다. 2번은 거짓 출하나 입고를 만들지 않는다.

### 이번에 살펴보고 뺀 것

| 것 | 까닭 |
|---|---|
| 여러 공급처에 값을 묻고 견주기 | 위 비교표에서 이미 뺐다. 단가 이력이 있고, 작은 업체는 전화로 묻는다는 판단이 그대로다 |
| 담당자별 매출 | 수주와 전표에 담당자가 없어 지금 자료로는 안 된다. 사무 보는 사람이 한둘이면 아쉬움도 작다 |
| 모든 문서를 한 번에 찾기 | 지난번에 뺀 까닭이 그대로다. 목록마다 찾기가 있다 |
| 공급처의 월말 전표를 한꺼번에 | 공급처가 보낸 번호와 합계를 한 장씩 맞춰야 한다. 저절로 만들면 그 확인이 사라진다 |

## 다시 볼 때

- 파일럿 업체가 정해지면 그 업체의 하루 일로 순서를 다시 본다. 지금 순서는 공개 자료로 한 판단이고 사용자에게 확인한 것이 아니다.
- 사이트를 열 수 있는 환경에서 위 링크를 원문과 맞춰 보고 날짜를 고친다.
