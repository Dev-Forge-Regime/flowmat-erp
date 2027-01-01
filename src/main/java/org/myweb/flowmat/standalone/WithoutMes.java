package org.myweb.flowmat.standalone;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.myweb.flowmat.domain.inventory.application.publicapi.LotReceiptChecks;
import org.myweb.flowmat.domain.inventory.application.publicapi.PickWorkOrders;
import org.myweb.flowmat.domain.inventory.application.publicapi.WorkOrderAllocations;
import org.myweb.flowmat.global.exception.BusinessException;
import org.myweb.flowmat.global.exception.ErrorCode;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * What MES answers inventory in FlowMat, answered for an ERP that runs alone: there are no work orders, so none has stock
 * allocated, and no item has a receipt check.
 */
@Configuration
class WithoutMes {

    @Bean
    PickWorkOrders noWorkOrders() {
        return new PickWorkOrders() {
            @Override
            public Optional<PickWorkOrder> findProjectWorkOrder(String projectId, String workOrderId) {
                return Optional.empty();
            }

            @Override
            public Map<String, PickWorkOrder> findWorkOrders(Collection<String> workOrderIds) {
                return Map.of();
            }
        };
    }

    @Bean
    WorkOrderAllocations noAllocations() {
        return new WorkOrderAllocations() {
            @Override
            public List<OpenAllocation> lockOpen(String projectId, String workOrderId) {
                throw notFound();
            }

            @Override
            public LockedAllocation lock(String projectId, String workOrderId, String allocationId) {
                throw notFound();
            }

            @Override
            public void move(String projectId, String workOrderId, String allocationId, String sourceInventoryId,
                             String destinationInventoryId, BigDecimal quantity) {
                throw notFound();
            }

            private BusinessException notFound() {
                return new BusinessException(ErrorCode.NOT_FOUND);
            }
        };
    }

    @Bean
    LotReceiptChecks noReceiptChecks() {
        return new LotReceiptChecks() {
            @Override
            public Set<String> checkedItems(String projectId) {
                return Set.of();
            }

            @Override
            public Map<String, Open> open(Map<String, String> itemOfLot) {
                return Map.of();
            }
        };
    }
}
