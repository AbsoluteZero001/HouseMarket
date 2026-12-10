package com.springboot.springboothousemarket.Service;

import com.springboot.springboothousemarket.Entity.Users;
import com.springboot.springboothousemarket.Mapper.RegisterRequestMapper;
import com.springboot.springboothousemarket.dto.BusinessException;
import com.springboot.springboothousemarket.dto.LoginFailedException;
import com.springboot.springboothousemarket.dto.RegisterRequest;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;

/**
 * 注册/登录服务。
 * <p>
 * 注册闭环设计：所有新账号一律以 TENANT 角色起步；
 * 注册时选择"房东"视为同时提交房东入驻申请（同一事务写入 sysuser + landlord_application），
 * 管理员审核通过后由 LandlordApplicationService 将角色升级为 LANDLORD。
 */
@Service
public class RegisterRequestServiceImpl implements RegisterRequestService {

    private static final Set<String> REGISTER_ROLES = Set.of("TENANT", "LANDLORD");

    private final RegisterRequestMapper mapper;
    private final UsersService usersService;
    private final PasswordEncoder passwordEncoder;
    private final LandlordApplicationService landlordApplicationService;

    public RegisterRequestServiceImpl(RegisterRequestMapper mapper, UsersService usersService,
                                      PasswordEncoder passwordEncoder,
                                      LandlordApplicationService landlordApplicationService) {
        this.mapper = mapper;
        this.usersService = usersService;
        this.passwordEncoder = passwordEncoder;
        this.landlordApplicationService = landlordApplicationService;
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = "home:stats", allEntries = true)
    public void register(RegisterRequest user) {
        String role = user.getRole() == null ? "" : user.getRole().toUpperCase();
        if (!REGISTER_ROLES.contains(role)) {
            throw new BusinessException("仅支持注册租客或房东账号");
        }
        if (user.getUsername() == null || user.getUsername().isBlank()) {
            throw new BusinessException("用户名不能为空");
        }
        String trimmedUsername = user.getUsername().trim();
        if (trimmedUsername.length() > 100) {
            throw new BusinessException("用户名长度不能超过100个字符");
        }
        if (user.getPassword() == null || user.getPassword().length() < 6) {
            throw new BusinessException("密码长度不能少于6位");
        }
        if (user.getPassword().length() > 64) {
            throw new BusinessException("密码长度不能超过64位");
        }
        String trimmedNickname = user.getNickname() == null ? "" : user.getNickname().trim();
        if (trimmedNickname.length() > 100) {
            throw new BusinessException("昵称长度不能超过100个字符");
        }
        user.setUsername(trimmedUsername);
        Users exist = usersService.getUserByUsername(trimmedUsername);
        if (exist != null) {
            throw new BusinessException("用户已存在");
        }
        user.setRole("TENANT");
        user.setStatus("normal");
        user.setNickname(trimmedNickname.isEmpty() ? defaultNickname(role) : trimmedNickname);
        user.setAvatar("/uploads/avatars/default.png");
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        try {
            mapper.register(user);
        } catch (DuplicateKeyException duplicate) {
            // 兜底：并发注册，或历史数据（逻辑删除前未释放用户名的老账号）
            // 都会撞上 sysuser.uk_username 唯一索引。
            // 前置的「用户已存在」检查存在竞态窗口（两个请求同时通过检查），
            // 因此这里必须把唯一键冲突转成可预期的业务错误，
            // 否则会落到全局异常处理器的「编程错误」分支、对外返回 500。
            throw new BusinessException("用户名已被占用，请更换后重试");
        }

        // 选择"房东"= 注册即提交入驻申请，审核通过后角色才真正升级
        if ("LANDLORD".equals(role)) {
            Long userId = user.getId();
            if (userId == null) {
                Users created = usersService.getUserByUsername(user.getUsername());
                userId = created != null ? created.getId() : null;
            }
            if (userId != null) {
                landlordApplicationService.submit(userId, user.getUsername(), null, null);
            }
        }
    }

    private String defaultNickname(String role) {
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        long count = usersService.lambdaQuery()
                .eq(Users::getRole, role)
                .apply("DATE(register_time) = CURDATE()")
                .count();
        String prefix = "LANDLORD".equals(role) ? "房东" : "租客";
        return prefix + date + (count + 1);
    }

    @Override
    public RegisterRequest login(String username, String password, String role) {
        if (username == null || username.isBlank() || password == null) {
            throw new LoginFailedException("用户名或密码错误");
        }
        RegisterRequest user = mapper.findUserByUsername(username.trim());

        if (user == null || !passwordEncoder.matches(password, user.getPassword())) {
            // 凭据错误用专门的异常类型：只有这一类失败才计入 IP 维度的撞库计数，
            // 账号被禁用之类的状态类错误不应牵连共享出口 IP 的正常用户。
            throw new LoginFailedException("用户名或密码错误");
        }
        if (!"normal".equals(user.getStatus())) {
            throw new BusinessException("账号已被禁用，请联系管理员");
        }

        // 登录不再按请求中的 role 强校验：账号实际角色以数据库为准，
        // 角色会随管理员审核（房东入驻）动态变化，前端以登录响应中的角色跳转
        return user;
    }
}
