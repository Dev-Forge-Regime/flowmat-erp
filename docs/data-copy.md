# FlowMat의 ERP 기록을 이 서비스로 옮겨 보기

골라 준 프로젝트의 ERP 기록을 FlowMat DB의 **사본**에서 이 서비스의 **빈 DB**로 복사하고, 두 쪽이 같은지 대조하는 도구다. 지금까지는 지어낸 기록으로만 돌려 보았다.

> **회사를 실제로 전환하는 일은 여기에 없다.** 언제, 어느 회사를 전환할지는 소유자가 정한다. 도구가 "두 쪽이 같다"고 해도 전환된 것이 아니다. FlowMat은 계속 자기 기록으로 일한다. 운영 DB에는 연결하지 않는다.

## 옮길 수 없는 프로젝트

다음을 하나라도 쓰면 거절하고, 무엇이 몇 건 있는지 말한다. 이유는 [ADR-001](adr/ADR-001-standalone-service.md)의 "Who has to wait"에 있다. 지운 것이나 끝난 것도 센다.

| 쓰는 것 | 보는 표 |
|---|---|
| 생산 | `work_order`, `production_run`, `stock_allocation`, 생산이 만든 LOT과 LOT 계보 |
| 입고 LOT 검사 | `quality_inspection`, 쓰고 있는 `inspection_standard`, 검사를 마쳐야 LOT을 쓰는 품목 |
| FlowMat의 CRM | `opportunity` |
| 외부 연동 | 지우지 않은 `integration_job` |

## 해 보기

도구는 서비스 이미지에 들어 있다. 아래는 [설치 안내](install.md)의 compose를 쓸 때다.

1. **빈 DB를 만든다.** 서비스를 한 번 띄우면 표가 생긴다. 그다음 서비스를 멈춘다.
   ```bash
   C="docker compose -f deploy/compose.example.yaml --env-file deploy/.env"
   $C up -d --wait erp-db erp && $C stop erp
   ```
2. **FlowMat DB의 사본을 만든다.** FlowMat 백업을 버릴 Postgres에 복원한다. 백업이 `pg_dump -Fc` 파일일 때:
   ```bash
   read -rs POSTGRES_PASSWORD && export POSTGRES_PASSWORD
   docker run -d --name flowmat-copy --network flowmat-erp_default -e POSTGRES_PASSWORD postgres:16
   until docker exec flowmat-copy pg_isready -q -h 127.0.0.1 -U postgres; do sleep 1; done
   docker exec -i flowmat-copy pg_restore -U postgres -d postgres --no-owner --no-privileges < flowmat.dump
   ```
3. **옮긴 것으로 표시한다.** 표시가 없거나 FlowMat이 V200 전의 판이면 도구가 거절한다. 전환하는 날과 같은 순서로 해 보는 것이라 사본에도 한다. FlowMat 저장소의 문장을 쓴다.
   ```bash
   docker exec -i flowmat-copy psql -U postgres -d postgres -v project=<프로젝트 id> -v product=erp -v by=rehearsal \
     < <FlowMat 저장소>/scripts/product-move/moved.sql
   ```
4. **복사한다.** 프로젝트 id는 쉼표로 잇는다. 한 DB에 넣을 프로젝트는 한 번에 모두 적는다. 비밀번호는 환경 변수로만 주고, 명령줄에는 이름만 적는다. 값을 적으면 프로세스 목록에 보인다.
   ```bash
   export ERP_COPY_SOURCE_PASSWORD="$POSTGRES_PASSWORD"
   export ERP_COPY_TARGET_PASSWORD="$(sed -n 's/^ERP_DB_PASSWORD=//p' deploy/.env)"
   copy() { $C run --rm --no-deps -T --entrypoint java -e ERP_COPY_SOURCE_PASSWORD -e ERP_COPY_TARGET_PASSWORD erp \
     -Dloader.main=org.myweb.flowmat.migration.ErpDataCopy -cp app.jar org.springframework.boot.loader.launch.PropertiesLauncher \
     "$1" --projects="$2" --source-url=jdbc:postgresql://flowmat-copy:5432/postgres --source-user=postgres \
     --target-url=jdbc:postgresql://erp-db:5432/erp --target-user=erp; }
   copy copy <프로젝트 id>,<프로젝트 id> > copy.txt; echo $?
   ```
   `copy verify <프로젝트 id>`는 아무것도 쓰지 않고 대조만 다시 한다. 표시가 없어도 된다.
5. 다 보았으면 사본과 비밀번호를 지운다: `docker rm -f -v flowmat-copy; unset POSTGRES_PASSWORD ERP_COPY_SOURCE_PASSWORD ERP_COPY_TARGET_PASSWORD`.

소스에서 바로 돌릴 때는 `./gradlew copyData -PcopyArgs="copy --projects=... --source-url=... ..."`이다. 비밀번호는 같은 환경 변수로 준다.

**`copy.txt`와 사본에는 거래처 이름과 금액이 있다.** 백업과 같이 다루고, 본 뒤에 지운다. 실패 메시지에도 기록 한 줄이 들어갈 수 있다.

## 결과 읽기

| 끝난 값 | 뜻 |
|---|---|
| 0 | 두 쪽이 같다 |
| 1 | 대조만 했는데 다르다. 또는 같지만 FlowMat의 기록에 먼저 볼 것이 있다 |
| 2 | 거절했거나 실패했다. 아무것도 쓰지 않았다 |

```
[표마다 건수와 내용]
  같음   sales_invoice                      FlowMat 2건, 새 서비스 2건
[받을 돈 (거래처)] 1줄, 다른 줄 0
  같음 prj-1 · Bakery [5f0c…]: 청구 42400, 받음 28500, 잔액 13900, 아직 배분 안 함 9500
[다음 문서 번호] 2줄, 다른 줄 0
  같음 prj-1 · 수주: 3건, 다음 SO-0004
결과: 두 쪽이 같다.
```

- **표마다** 건수와 모든 칼럼의 내용(체크섬)을 견준다. 한 글자만 달라도 "다름"이다.
- **재고**는 품목·장소·LOT마다 수량, 예약, 가용을 견준다.
- **재고와 수불부 합계**는 맞지 않는 재고만 보인다. 0줄이어야 한다.
- **받을 돈, 줄 돈**은 거래처마다 청구, 받은 돈(준 돈), 잔액, 아직 배분하지 않은 돈이다. 화면의 미수금·미지급금과 같은 셈이다.
- **마감한 달**, 그리고 문서 종류마다 **다음 번호**. 번호는 취소한 문서까지 센 건수 다음이다.
- **확인 필요**는 두 쪽이 같지만 FlowMat에 원래 있던 문제다. 재고와 수불부가 다르거나, 다음 번호를 이미 쓴 문서가 있을 때 나온다. FlowMat에서 먼저 바로잡고 처음부터 다시 한다.

한 항목에 20줄까지 보이고, 다른 줄이 먼저 나온다. 비교는 모두 한다.

## 중간에 멈추면, 다시 하기

복사는 한 트랜잭션이고, 대조해서 같을 때만 남긴다. 그래서 **멈추거나 실패하면 대상은 비어 있다.** 원인을 없애고 같은 명령을 다시 돌린다.

| 보이는 것 | 할 일 |
|---|---|
| `아직 옮길 수 없다` | 위 "옮길 수 없는 프로젝트" |
| `표시되지 않은 프로젝트가 있다` | FlowMat에서 먼저 표시한다(위 3번). 표시 없이 옮기면 그 뒤에도 FlowMat에 ERP 기록이 쓰인다 |
| `project_product_move 표가 없다` | FlowMat이 V200 전의 판이다. 먼저 올린다 |
| `대상에 이미 기록이 있다` | 이미 복사했거나 누가 서비스를 썼다. 아래처럼 새 DB로 한다 |
| `두 DB의 표가 맞지 않는다` | FlowMat과 이 서비스의 판이 다르다. 나온 칼럼을 보고 [판을 맞춘다](extraction.md) |
| `lock timeout` | 서비스나 다른 복사가 대상에 쓰고 있거나, FlowMat에서 그 프로젝트의 ERP 쓰기나 표시 바꾸기가 끝나지 않았다. 서비스를 멈추고 다시 한다 |
| `… 표를 옮기다 멈췄다` | 그 표의 기록을 대상이 받지 않았다. 메시지를 보고 FlowMat의 기록을 본다 |

이미 채운 DB에 덧붙이거나 바뀐 것만 다시 옮기지 않는다. 처음부터 다시 하려면 **옮겨 보기용 DB를 통째로 버리고** 1번부터 한다. 사람들이 쓰기 시작한 DB에서는 하지 않는다.

```bash
$C down && docker volume rm flowmat-erp_erp-data     # 이 DB의 기록이 모두 없어진다
```

## FlowMat으로 돌려놓기

전환한 뒤 새 서비스를 쓸 수 없게 되었을 때, 여기서 쓴 기록을 FlowMat으로 되가져오는 길이다. 무엇을 왜 이렇게 정했는지는 [ADR-002](adr/ADR-002-going-back.md)(제안)에 있다. **이것도 사본으로 해 보기만 한다.** 실제로 돌아가는 일은 소유자가 정한다.

원본과 대상은 복사할 때와 **똑같이** 적는다. `source`는 언제나 FlowMat이고 `target`은 이 서비스다. 이때는 FlowMat에 쓰므로 `source` 사용자에게 쓰기 권한이 있어야 한다.

```bash
$C stop erp                                # 아무도 쓰지 않게 한다
copy try-return <프로젝트 id> > try.txt     # 끝까지 해 보고 되돌린다. FlowMat은 그대로다
copy return <프로젝트 id> > return.txt      # 돌려놓는다
```

- **id로 견주어 더하고, 고치고, 지운다.** 줄을 지웠다가 다시 넣지 않는다. FlowMat의 검사 기준이나 부적합이 그 품목과 LOT을 가리키고 있기 때문이다.
- 문서 번호, 마감한 달, 수불부가 여기 있는 그대로 간다. 다음 번호는 이어진다.
- `try.txt`의 `[FlowMat에서 바뀔 것]`에 표마다 몇 건을 더하고 고치고 지우는지 나온다. 지우는 건수를 꼭 본다.
- 한 트랜잭션이고, 복사할 때와 같은 대조로 두 쪽이 같을 때만 남긴다. 멈추면 FlowMat은 그대로다.
- 다른 회사의 기록과 FlowMat의 다른 표는 건드리지 않는다. **도는 동안 다른 회사는 FlowMat에서 평소처럼 ERP 기록을 쓴다.** 돌려놓는 프로젝트만 잠근다.
- **끝난 것을 본 다음에 FlowMat의 표시를 거둔다**(FlowMat의 `scripts/product-move/returned.sql`). 그때까지 그 프로젝트는 어느 쪽에도 쓸 수 없다. 먼저 거두면 도구가 거절한다.
- 명령이 끝나기 전에 연결이 끊겨 결과를 모르면 `copy verify`로 본다. 같으면 돌려놓은 것이고, 다르면 FlowMat은 그대로다.
- 돌려놓은 뒤에는 여기서 쓰지 않는다. 다시 옮길 때는 새 DB에 처음부터 복사한다.

| 거절하는 말 | 까닭과 할 일 |
|---|---|
| `표시되지 않은 프로젝트가 있다` | FlowMat에 옮긴 표시가 없다. 이미 거두었다면 그 뒤에 FlowMat에 쓴 기록이 있는지부터 본다 |
| `옮긴 뒤에 FlowMat에서도 ERP 기록이 바뀌었다` | 누가 FlowMat에도 썼다. 덮어쓰면 그것을 잃는다. 나온 표를 보고 사람이 정한다 |
| `FlowMat의 DB가 바뀌었다` | 옮긴 뒤에 FlowMat의 마이그레이션이 더 돌았다. 옮길 때의 판과 지금 판이 나온다. 칼럼이 같아도 돌려놓지 않는다 |
| `더하기만 하는 기록이 여기서 바뀌거나 없어졌다` | 수불부, 입고, 청구서 줄처럼 더하기만 하는 기록 23개 표는 바뀔 수 없다. 무언가 잘못되었으니 덮어쓰지 말고 까닭을 찾는다 |
| `새로 쓰기 시작한 것이 있어` | 그 사이 FlowMat에서 생산, 검사, CRM, 연동을 시작했다 |
| `14일이 지났다` | 이제 돌아가지 않는다. 여기서 고치거나 이 서비스의 백업을 복원한다 |
| `옮겨 온 프로젝트가 아니다` | 이 DB에 옮길 때의 기록(`flowmat_copy` 표)이 없다 |
| `단위가 두 쪽에서 다르다` | 단위는 모든 회사가 함께 쓴다. 새 단위는 더하지만 있는 것은 바꾸지 않는다 |
| `맞바꾸어 차례로 고칠 수 없다` | 두 품목이 코드를 서로 바꾼 것 같은 경우다. 여기서 하나의 이름을 바꾼 뒤 다시 한다 |
| `… 표를 돌려놓다 멈췄다` | FlowMat의 규칙이나 다른 기록이 막았다. 예를 들어 여기서 없앤 줄을 FlowMat의 검사 기준이 가리킨다 |

돌려놓아도 잃는 것: 여기서 아직 보내지 않은 알림. 그리고 이 서비스를 백업에서 복원한 적이 있으면 백업 뒤에 쓴 기록.

## 순서

| | 순서 |
|---|---|
| 전환 | FlowMat에서 **표시** → 복사 → 대조 → 새 서비스를 **연다** |
| 되돌리기 | 새 서비스를 멈춘다 → 돌려놓기가 **커밋된다** → FlowMat에서 표시를 **거둔다** |

- 표시하면 FlowMat은 그 프로젝트의 ERP 쓰기를 거절한다(FlowMat ADR-124). 한 건이라도 쓰면 돌아갈 길이 막히기 때문이다. 날마다의 순서는 FlowMat의 `docs/operations/erp-move.md`에 있다.
- 도구는 FlowMat의 ERP 쓰기가 얻는 것과 같은 키를 프로젝트마다 잠근다: `pg_advisory_xact_lock(hashtextextended('product-move|erp|<project_id>', 0))`. 표시는 그다음에 읽고, 끝날 때까지 쥔다.
- 전환한 뒤 14일 동안은 FlowMat에 마이그레이션이 있는 판을 내지 않아야 한다. 내면 돌아갈 길이 끝난다.

## 걸린 시간

지어낸 기록 **2,007,009건**(수불 100만, 수주 10만과 줄 30만, 청구서 10만과 줄 30만, 입금 8만)을 복사하고 대조하는 데 **42.5초**, 대조만은 8초 걸렸다. CPU 4개인 한 기계에서 두 Postgres를 메모리 디스크에 두고 잰 값이라 실제 디스크와 네트워크에서는 더 걸린다. 회사의 시간은 그 회사의 사본으로 잰다. 도구의 메모리는 256 MB로 충분했다.

같은 기록에서 재고 11,111건과 수불 11,111건, 수주 11,111건을 바꾸고 돌려놓는 데 **30.2초** 걸렸다. 바뀐 것이 적어도 전부를 대조하므로 시간은 회사의 기록 수를 따른다. 표를 통째로 잠그던 때에 잰 값이고, 그때는 그 가운데 23.5초 동안 다른 회사가 FlowMat에 ERP 기록을 쓰지 못했다. 지금은 기다리지 않는다. 걸리는 시간은 바꾼 뒤에 다시 재지 않았다.

## 무엇을 옮기나

id, 번호, 시각, 판(version)까지 그대로 옮긴다. 취소하거나 지운 표시가 있는 기록도 옮긴다. 번호는 건수로 매기므로 빠뜨리면 같은 번호가 다시 나온다.

| 영역 | 표 |
|---|---|
| 품목·단위 | `unit_master`, `item`, `item_setup_attributes`, `item_cost_history`, `item_disposal_cost`, `item_disposal_cost_history` |
| BOM | `bom_header`, `bom_line`, `bom_effectivity_change` |
| 거래처 | `partner`, `supplier`, `supplier_item` |
| 재고 | `storage_location`, `place_safety_stock`, `inventory_setting`, `inventory`, `lot_master`, `lot_status_event`, `lot_trace`, `inventory_transaction`, `inventory_count_plan`, `inventory_count_plan_line`, `warehouse_task`, `stock_alert` |
| 구매 | `purchase_setting`, `purchase_approval_step`, `purchase_order`, `purchase_order_line`, `purchase_order_approval`, `purchase_order_date_change`, `purchase_receipt`, `purchase_return`, `purchase_credit`, `purchase_credit_change`, `purchase_cost`, `purchase_cost_share` |
| 영업 | `sales_price`, `sales_price_tier`, `customer_item_code`, `sales_order`, `sales_order_line`, `sales_order_date_change`, `sales_order_purchase`, `sales_order_reservation`, `sales_order_reservation_request`, `sales_shipment`, `sales_shipment_line`, `sales_return` |
| 받을 돈 | `billing_profile`, `accounting_profile`, `billing_period_close`, `sales_invoice`, `sales_invoice_line`, `invoiced_shipment`, `sales_credit_note`, `sales_credit_note_line`, `sales_credit_note_allowance`, `credited_return`, `sales_write_off`, `customer_payment`, `payment_allocation`, `payment_release`, `customer_refund`, `collection_contact`, `bank_depositor_memory` |
| 줄 돈 | `purchase_invoice`, `purchase_invoice_line`, `invoiced_receipt`, `unbilled_receipt_close`, `purchase_credit_note`, `purchase_credit_note_line`, `purchase_credit_note_credit`, `supplier_payment`, `supplier_payment_allocation`, `supplier_payment_credit`, `supplier_payment_release`, `supplier_refund`, `bank_payee_memory`, `expense_plan`, `company_expense` |

`unit_master`는 모든 프로젝트가 함께 쓰는 표라 통째로 옮긴다. 이 서비스가 처음에 넣은 단위는 FlowMat의 것으로 바뀐다.

**옮기지 않는 표:** `outbox_event`, `outbox_delivery`. FlowMat이 보냈거나 보낼 알림이고, 옮기면 두 번 나간다. `flowmat_copy`는 이 서비스에만 있다. 복사할 때 표마다 건수와 체크섬, FlowMat DB의 판을 적어 두고, 돌려놓을 때 FlowMat이 그대로인지 이것으로 본다.

**다른 제품을 가리키는 칼럼:**

| 칼럼 | 가리키는 것 | 값 |
|---|---|---|
| `lot_master.production_run_id`, `lot_trace.production_run_id`, `lot_trace.process_id` | 생산 | 비어 있다. 값이 있는 프로젝트는 거절한다 |
| `warehouse_task.work_order_id`, `warehouse_task.allocation_id` | 생산 | 작업지시가 없으므로 비어 있다 |
| `purchase_return.nonconformity_id` | FlowMat의 부적합 | 그대로 둔다. 화면에는 함께 옮긴 번호(`ncr_no`)가 보인다 |
| `project_id`, `created_by`, `approved_by`, `assigned_to` 등 | FlowMat의 프로젝트와 사용자 | 그대로 둔다. 둘 다 FlowMat에 남고 id로 찾는다 |

**FlowMat에 남는 것:** 프로젝트, 구성원, 사용자, 권한, 공휴일, 지난 알림, 흐름과 규칙, 부적합, CRM의 담당자와 연락 기록. 켜져 있는 규칙, 부적합, 보내지 않은 알림, 켜져 있는 생산 기능은 결과 끝에 건수로 알려 준다.

## 다루지 않는 것

- **전환.** 표시를 하거나 거두지 않고, 주소를 바꾸지 않는다. 표시는 운영자가 FlowMat에서 한다.
- FlowMat의 원래 기록은 지우지 않는다. 표시가 있는 동안 FlowMat에서 볼 수만 있다.
- 이미 기록이 있는 DB에 회사를 더 넣기.
- 프로젝트를 알 수 없는 기록. 예를 들어 BOM 머리글이 없는 `bom_line`은 어느 프로젝트의 것도 아니어서 옮기지 않고, 세지도 않는다.
- 실제 회사의 기록. 오래된 기록에 지금 규칙과 맞지 않는 것이 있으면 여기서 처음 드러날 수 있다.

## CRM의 도구와 다른 점

CRM의 [옮기기 도구](https://github.com/Dev-Forge-Regime/flowmat-crm/blob/main/docs/migration.md)를 따랐다. 원본은 읽기만 하고, 한 트랜잭션으로 쓰고, 건수·합계·체크섬으로 대조한다. 다른 것은 ERP라서 그렇다.

| | CRM | ERP | 이유 |
|---|---|---|---|
| 대상 | 몇 번이고 덮어쓴다 | 비어 있을 때만 | 수불부와 잔액은 서로 맞아야 해서 일부만 새것이면 틀린다 |
| 범위 | 모두 | 고른 프로젝트 | 생산을 쓰는 회사는 옮길 수 없다 |
| 원본 읽기 | 표마다 따로 | 모든 표를 한 시점으로 | 쓰는 중에 읽어도 문서와 재고가 어긋나지 않는다 |
| 대조 뒤 | 달라도 남긴다 | 다르면 되돌린다 | 틀린 장부가 남지 않는다 |
| 되가져오기 | 방향을 바꿔 복사한다 | `return`. 견주어 고친다 | 다른 표가 가리키는 줄이 있고, 지운 줄도 지워야 한다 |
| 비우기 | `rollback` | 없다. DB를 새로 만든다 | 장부를 지우는 명령을 두지 않는다 |

## 리허설

`ErpDataCopyRehearsalTest`와 `ErpDataReturnRehearsalTest`가 CI마다 버리는 Postgres에서 같은 일을 한다. 원본의 표는 FlowMat의 V200까지를 그대로 뽑은 것이다(`src/test/resources/flowmat-source/`, 만드는 법은 [extraction.md](extraction.md)). 지어낸 회사의 기록은 서비스 자신이 적는다. 코드가 FlowMat과 같아서 FlowMat이 남길 기록과 같다.
