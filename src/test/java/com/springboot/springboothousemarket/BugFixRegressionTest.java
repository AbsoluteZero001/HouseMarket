package com.springboot.springboothousemarket;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.springboot.springboothousemarket.Controller.ChatController;
import com.springboot.springboothousemarket.Entity.Appointment;
import com.springboot.springboothousemarket.Entity.IdentityVerification;
import com.springboot.springboothousemarket.Entity.LandlordApplication;
import com.springboot.springboothousemarket.Entity.Notification;
import com.springboot.springboothousemarket.Entity.Users;
import com.springboot.springboothousemarket.Service.AppointmentService;
import com.springboot.springboothousemarket.Service.HousesService;
import com.springboot.springboothousemarket.Service.IdentityVerificationService;
import com.springboot.springboothousemarket.Service.LandlordApplicationService;
import com.springboot.springboothousemarket.Service.NotificationService;
import com.springboot.springboothousemarket.Service.RegisterRequestService;
import com.springboot.springboothousemarket.Service.UsersService;
import com.springboot.springboothousemarket.common.HouseStatus;
import com.springboot.springboothousemarket.dto.BusinessException;
import com.springboot.springboothousemarket.dto.HouseCreateDTO;
import com.springboot.springboothousemarket.dto.HouseDetailVO;
import com.springboot.springboothousemarket.dto.HouseListVO;
import com.springboot.springboothousemarket.dto.HouseUpdateDTO;
import com.springboot.springboothousemarket.dto.RegisterRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 本轮全项目缺陷修复的后端回归测试。
 */
@SpringBootTest
@Transactional
class BugFixRegressionTest {

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private HousesService housesService;

    @Autowired
    private UsersService usersService;

    @Autowired
    private RegisterRequestService registerRequestService;

    @Autowired
    private LandlordApplicationService landlordApplicationService;

    @Autowired
    private IdentityVerificationService identityVerificationService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private ChatController chatController;

    private Users user(Long id, String role) {
        Users u = new Users();
        u.setId(id);
        u.setRole(role);
        return u;
    }

    @Test
    void blankRequestIdDoesNotCollideAcrossTenants() {
        Appointment a1 = new Appointment();
        a1.setHouseId(1L);
        a1.setTime(LocalDateTime.now().plusDays(4).withHour(10).withMinute(0));
        a1.setLocation("望京SOHO");
        a1.setRequestId("");

        Appointment a2 = new Appointment();
        a2.setHouseId(1L);
        a2.setTime(LocalDateTime.now().plusDays(4).withHour(11).withMinute(0));
        a2.setLocation("望京SOHO");
        a2.setRequestId("   ");

        Appointment created1 = appointmentService.createAppointment(a1, user(5L, "TENANT"));
        Appointment created2 = appointmentService.createAppointment(a2, user(6L, "TENANT"));

        assertNotNull(created1.getId());
        assertNotNull(created2.getId());
        assertNotEquals(created1.getId(), created2.getId());
        assertEquals(5L, created1.getTenantId());
        assertEquals(6L, created2.getTenantId());
    }

    @Test
    void adminGetAllAppointmentsIncludesDetails() {
        List<Appointment> all = appointmentService.getAllAppointments(null);
        assertFalse(all.isEmpty());
        Appointment first = all.get(0);
        assertNotNull(first.getHouse(), "管理员预约列表应关联房源信息");
        assertNotNull(first.getTenant(), "管理员预约列表应关联租客信息");
        assertNotNull(first.getLandlord(), "管理员预约列表应关联房东信息");
    }

    @Test
    void landlordApplicationSyncsPhoneAndSecondRejectSendsNotification() throws Exception {
        String uname = "app_fix_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        RegisterRequest req = new RegisterRequest();
        req.setUsername(uname);
        req.setPassword("123456");
        req.setRole("TENANT");
        registerRequestService.register(req);
        Users tenant = usersService.getUserByUsername(uname);
        assertNotNull(tenant);

        LandlordApplication app1 = landlordApplicationService.apply(tenant, "赵测试", "13911112222");
        assertTrue(landlordApplicationService.reject(app1.getId(), 1L, "首次资料不足"));

        // 确保下一轮提交时间戳与上一轮不同
        Thread.sleep(15);
        landlordApplicationService.apply(tenant, "赵测试", "13911113333");
        assertTrue(landlordApplicationService.reject(app1.getId(), 1L, "二次资料仍不足"));

        long rejectNotifs = notificationService.count(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, tenant.getId())
                .eq(Notification::getType, "LANDLORD_REJECTED"));
        assertEquals(2L, rejectNotifs, "驳回→重提→再驳回时两条通知都必须落库");

        // 完成实名后重新提交并批准，需回填手机号到 sysuser
        Thread.sleep(15);
        String idCard = "11010119910505" + ThreadLocalRandom.current().nextInt(1000, 10000);
        IdentityVerification iv = identityVerificationService.submit(tenant, "赵测试", idCard);
        assertTrue(identityVerificationService.approve(iv.getId(), 1L, "ok"));

        landlordApplicationService.apply(usersService.getUserById(tenant.getId()), "赵测试", "13911114444");
        assertTrue(landlordApplicationService.approve(app1.getId(), 1L, "通过"));

        Users upgraded = usersService.getUserById(tenant.getId());
        assertEquals("LANDLORD", upgraded.getRole());
        assertEquals("13911114444", upgraded.getPhone(), "审批通过后应将入驻联系电话同步到用户档案");
    }

    @Test
    void houseReReviewAfterEditCreatesNewNotification() throws Exception {
        HouseCreateDTO dto = new HouseCreateDTO();
        dto.setTitle("二次送审房源测试");
        dto.setType("平层");
        dto.setLayout("两室一厅");
        dto.setDistrict("海淀区");
        dto.setCommunity("独特测试社区XYZ");
        dto.setArea(new BigDecimal("80"));
        dto.setPrice(new BigDecimal("5000"));
        dto.setAddress("海淀路1号");

        Users landlord = usersService.getUserById(2L);
        HouseDetailVO created = housesService.createHouse(dto, landlord);
        Users admin = user(1L, "ADMIN");

        HouseDetailVO approved1 = housesService.reviewHouse(created.getId(), true, "首次通过", admin);
        assertEquals(HouseStatus.NORMAL, approved1.getStatus());

        Thread.sleep(15);
        HouseUpdateDTO updateDTO = new HouseUpdateDTO();
        updateDTO.setTitle("二次送审房源测试-修改");
        HouseDetailVO edited = housesService.updateHouse(created.getId(), updateDTO, landlord);
        assertEquals(HouseStatus.PENDING_REVIEW, edited.getStatus());

        HouseDetailVO approved2 = housesService.reviewHouse(created.getId(), true, "二次通过", admin);
        assertEquals(HouseStatus.NORMAL, approved2.getStatus());

        long houseApprovedNotifs = notificationService.count(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, 2L)
                .eq(Notification::getType, "HOUSE_APPROVED")
                .eq(Notification::getRelatedId, created.getId()));
        assertEquals(2L, houseApprovedNotifs, "房源编辑重审后第二次审核结果通知不能被幂等键吞掉");
    }

    @Test
    void keywordSearchMatchesCommunityName() {
        String markerCommunity = "专属小区Marker" + UUID.randomUUID().toString().replace("-", "").substring(0, 6);
        HouseCreateDTO dto = new HouseCreateDTO();
        dto.setTitle("精装好房");
        dto.setType("平层");
        dto.setLayout("一室一厅");
        dto.setDistrict("朝阳区");
        dto.setCommunity(markerCommunity);
        dto.setArea(new BigDecimal("50"));
        dto.setPrice(new BigDecimal("4000"));
        dto.setAddress("测试路88号");

        HouseDetailVO created = housesService.createHouse(dto, user(1L, "ADMIN"));
        Page<HouseListVO> page = housesService.getHouseListVO(
                markerCommunity, null, null, null, null, null, null, null, HouseStatus.NORMAL, 1, 20);
        assertTrue(page.getRecords().stream().anyMatch(h -> created.getId().equals(h.getId())),
                "按小区名称搜索应能命中对应房源");
    }

    @Test
    void invalidLandlordIdAndOverlongTagsThrowBusinessException() {
        HouseCreateDTO dto = new HouseCreateDTO();
        dto.setTitle("测试房源");
        dto.setLayout("一室一厅");
        dto.setArea(new BigDecimal("45"));
        dto.setPrice(new BigDecimal("3500"));
        dto.setAddress("测试地址");
        dto.setLandlordId(99999999L);

        assertThrows(BusinessException.class, () -> housesService.createHouse(dto, user(1L, "ADMIN")));

        dto.setLandlordId(2L);
        dto.setTags("标签".repeat(150));
        assertThrows(BusinessException.class, () -> housesService.createHouse(dto, user(1L, "ADMIN")));
    }

    @Test
    void registerTrimsUsernameAndRejectsOverlongNickname() {
        String raw = "trim_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        RegisterRequest req = new RegisterRequest();
        req.setUsername("  " + raw + "  ");
        req.setPassword("123456");
        req.setRole("TENANT");
        registerRequestService.register(req);

        assertNotNull(usersService.getUserByUsername(raw));

        RegisterRequest tooLong = new RegisterRequest();
        tooLong.setUsername("u_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
        tooLong.setPassword("123456");
        tooLong.setNickname("昵".repeat(120));
        tooLong.setRole("TENANT");
        assertThrows(BusinessException.class, () -> registerRequestService.register(tooLong));
    }

    @Test
    void chatControllerErrorHandlerReturnsFriendlyPayload() {
        Map<String, Object> err = chatController.handleBusinessException(new BusinessException("消息内容不能超过1000个字符"));
        assertEquals(false, err.get("success"));
        assertEquals("消息内容不能超过1000个字符", err.get("message"));
    }
}
