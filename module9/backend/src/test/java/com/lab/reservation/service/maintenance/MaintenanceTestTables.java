package com.lab.reservation.service.maintenance;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.lab.reservation.TestTables;
import com.lab.reservation.entity.maintenance.ConsumableMovement;
import com.lab.reservation.entity.maintenance.ConsumableStock;
import com.lab.reservation.entity.maintenance.EquipmentScrap;
import com.lab.reservation.entity.maintenance.FaultActionLog;
import com.lab.reservation.entity.maintenance.FaultReport;
import com.lab.reservation.entity.maintenance.MaterialRequest;
import org.apache.ibatis.builder.MapperBuilderAssistant;

final class MaintenanceTestTables {

    private MaintenanceTestTables() {
    }

    static void init() {
        TestTables.init();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "maintenance-test");
        for (Class<?> type : new Class<?>[]{
                FaultReport.class, FaultActionLog.class, EquipmentScrap.class,
                ConsumableStock.class, ConsumableMovement.class, MaterialRequest.class}) {
            TableInfoHelper.initTableInfo(assistant, type);
        }
    }
}
