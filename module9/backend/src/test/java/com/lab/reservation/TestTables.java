package com.lab.reservation;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.lab.reservation.entity.*;
public final class TestTables {
    public static void init() {
        for (Class<?> type : new Class<?>[]{Reservation.class, Equipment.class, User.class, UsageRecord.class, Lab.class, LabClosure.class, RescheduleRequest.class, EquipmentConfig.class, EquipmentStateRecord.class})
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), type);
    }
}
