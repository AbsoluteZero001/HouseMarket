package com.springboot.springboothousemarket.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.springboot.springboothousemarket.Entity.Appointment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 预约映射器接口
 * 继承自MyBatis-Plus提供的BaseMapper接口，提供了基础的CRUD操作
 * 使用@Mapper注解标记为MyBatis的映射器接口
 */
@Mapper
public interface AppointmentMapper extends BaseMapper<Appointment> {

    /**
     * 根据用户ID和状态获取预约记录，带关联信息
     *
     * @param userId 用户ID
     * @param status 预约状态
     * @return 预约记录列表
     */
    List<Appointment> selectAppointmentsWithDetails(@Param("userId") Long userId, @Param("status") String status);

    /**
     * 根据房东ID和状态获取收到的预约记录，带关联信息
     *
     * @param landlordId 房东ID
     * @param status     预约状态
     * @return 预约记录列表
     */
    List<Appointment> selectAppointmentsByLandlordIdWithDetails(@Param("landlordId") Long landlordId,
                                                                @Param("status") String status);

    /**
     * 管理员获取全量预约记录，带关联信息（房源/租客/房东）
     *
     * @param status 可选预约状态
     * @return 预约记录列表
     */
    List<Appointment> selectAllAppointmentsWithDetails(@Param("status") String status);
}