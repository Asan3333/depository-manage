package com.dreamchaser.depository_manage.controller;

import com.dreamchaser.depository_manage.entity.User;
import com.dreamchaser.depository_manage.exception.MyException;
import com.dreamchaser.depository_manage.mapper.UserMapper;
import com.dreamchaser.depository_manage.pojo.RestResponse;
import com.dreamchaser.depository_manage.pojo.StatusInfo;
import com.dreamchaser.depository_manage.security.bean.LoginRealms;
import com.dreamchaser.depository_manage.security.bean.LoginType;
import com.dreamchaser.depository_manage.security.bean.UserToken;
import com.dreamchaser.depository_manage.security.bean.VerificationCode;
import com.dreamchaser.depository_manage.security.pool.VerificationCodePool;
import com.dreamchaser.depository_manage.service.UserService;
import com.dreamchaser.depository_manage.utils.CaptchaUtil;
import com.dreamchaser.depository_manage.utils.CrudUtil;
import com.dreamchaser.depository_manage.utils.Md5;
import com.dreamchaser.depository_manage.utils.ObjectFormatUtil;
import org.springframework.beans.factory.annotation.Autowired;


import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

import static com.dreamchaser.depository_manage.utils.CrudUtil.deleteHandle;

import com.dreamchaser.depository_manage.security.annotation.RequiredAuthorities;


/**
 * 用户的相关接口
 * @author 金昊霖
 */
@RestController
public class UserController {
    @Autowired
    private LoginRealms loginRealms;
    @Autowired
    private UserService userService;
    @Autowired
    private UserMapper userMapper;


    /**
     * 注册用户（通常为手机或者邮箱注册）
     * @param map 参数列表，包括账号（手机注册就是phone，邮箱就是email）、密码
     * @return 成功则返回凭证，否则返回验证失败
     */
    @PostMapping("/register")
    public RestResponse register(@RequestBody Map<String,Object>map){
        String principal;
        Object password=map.get("pwd");
        Object code=map.get("code");
        UserToken userToken;
        //判断必要参数是否满足
        if (password==null||code==null){
            return CrudUtil.ID_MISS_RESPONSE;
        }

        //从map中获取对应参数，现在只支持手机号注册
        if (map.get("phone")!=null){
            principal=String.valueOf(map.get("phone"));
            userToken=new UserToken(LoginType.USER_PHONE,principal,String.valueOf(password));
        }else {
            return CrudUtil.ID_MISS_RESPONSE;
        }
        //验证码正确且成功插入数据
        if (checkCode(principal,String.valueOf(code))){
            //对密码进行加密然后存储用户信息
            map.put("pwd",Md5.crypt(String.valueOf(map.get("pwd"))));

            // 确保设置默认的仓库ID，避免空指针异常
            if (!map.containsKey("depositoryId") || map.get("depositoryId") == null) {
                map.put("depositoryId", -1);
            }

            //如果用户记录插入成功
            if (userService.insertUser(map)==1){
                String token= Md5.crypt(userToken.getPrincipal()+userToken.getInstant());
                //返回凭证
                return new RestResponse().setData(token);
            }
        }else {
            //验证码错误
            return CrudUtil.CODE_ERROR;
        }
        return new RestResponse().setStatus(450).setStatusInfo(new StatusInfo("注册失败，系统繁忙，请稍后再试！","注册失败"));
    }

    /**
     * 验证是否有此账号，然后发送验证码
     * @param map 主要认证主体，如账号，邮箱，qq的openID，wechat的code等
     * @return restResponse，附带凭证token
     */
    @PostMapping("/sendCode")
    public RestResponse sendCode(@RequestBody Map<String,Object> map){
        // 检查用户是否已存在
        Integer userCount = userService.checkUserExists(map);

        if (userCount == 0){
            String principal;

            System.out.println("=== sendCode 调试信息 ===");
            System.out.println("请求参数: " + map);

            if (map.containsKey("phone")){
                principal=String.valueOf(map.get("phone"));
                System.out.println("检测到手机号参数: " + principal);
            }else {
                System.out.println("未检测到手机号参数");
                return CrudUtil.ID_MISS_RESPONSE;
            }
            //创建一个验证码
            VerificationCode v=new VerificationCode();
            //将验证码存入验证码等待池
            VerificationCodePool.addCode(principal,v);

            try {
                //发送手机短信验证码
                System.out.println("准备发送手机短信验证码到: " + principal);
                sendSMS(principal, v.getCode());
                System.out.println("手机短信验证码发送成功");
                return new RestResponse();
            } catch (Exception e) {
                // 发送失败时移除验证码
                VerificationCodePool.removeCode(principal);
                return new RestResponse("", 500, new StatusInfo("验证码发送失败：" + e.getMessage(), "验证码发送失败"));
            }
        } else if (userCount > 1) {
            // 数据库中存在重复记录，需要清理
            return new RestResponse().setStatus(400).setStatusInfo(new StatusInfo("数据异常，存在重复账户，请联系管理员", "数据异常"));
        } else {
            // userCount == 1，用户已存在
            return new RestResponse("",304,new StatusInfo("发送验证码失败，该账户已存在！","发送验证码失败，该账户已存在！"));
        }
    }

    /**
     * 生成图形验证码
     * @param request HttpServletRequest
     * @param response HttpServletResponse
     */
    @GetMapping("/captcha")
    public void generateCaptcha(HttpServletRequest request, HttpServletResponse response) {
        try {
            // 生成验证码
            CaptchaUtil.CaptchaResult captchaResult = CaptchaUtil.generateCaptcha();

            // 将验证码存储到session中
            HttpSession session = request.getSession();
            session.setAttribute("captcha", captchaResult.getCode().toLowerCase());

            // 设置响应头
            response.setContentType("image/png");
            response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
            response.setHeader("Pragma", "no-cache");
            response.setDateHeader("Expires", 0);

            // 输出图片
            response.getOutputStream().write(captchaResult.getImageBytes());
            response.getOutputStream().flush();
        } catch (IOException e) {
            throw new MyException("生成验证码失败: " + e.getMessage());
        }
    }

    /**
     * 登录接口
     * @param map 登录信息
     *  loginType 登录方式，目前支持的有email,qq,wechat
     *  principal 主要认证主体，如账号，邮箱，qq的openID，wechat的code等
     *  credentials 类似于密码，如果是qq，wechat则不需要传改参数
     *  captcha 图形验证码
     *  restResponse，附带凭证token
     */
    @PostMapping("/login")
    public RestResponse login(@RequestBody Map<String,String> map, HttpServletRequest request) {
        // 验证图形验证码
        String inputCaptcha = map.get("captcha");
        if (inputCaptcha == null || inputCaptcha.trim().isEmpty()) {
            return new RestResponse().setStatus(400).setStatusInfo(new StatusInfo("验证码不能为空", "验证码不能为空"));
        }

        HttpSession session = request.getSession();
        String sessionCaptcha = (String) session.getAttribute("captcha");

        if (sessionCaptcha == null) {
            return new RestResponse().setStatus(400).setStatusInfo(new StatusInfo("验证码已过期，请刷新验证码", "验证码已过期"));
        }

        if (!inputCaptcha.toLowerCase().equals(sessionCaptcha)) {
            return new RestResponse().setStatus(400).setStatusInfo(new StatusInfo("验证码错误", "验证码错误"));
        }

        // 验证码验证通过，清除session中的验证码
        session.removeAttribute("captcha");

        UserToken userToken=new UserToken(LoginType.getType(map.get("loginType"))
                ,map.get("principal"),map.get("credentials"));
        return login(userToken);
    }

    /**
     * 退出登录,删除令牌的操作依据在拦截器中完成
     * @return RESPONSE200
     */
    @GetMapping("/logout")
    public RestResponse logout() {
        return CrudUtil.RESPONSE200;
    }

    @RequiredAuthorities({"系统管理员"})
    @GetMapping("/sys/users")
    public RestResponse findUsers(@RequestParam Map<String,Object> map) {
        return new RestResponse(userService.findUserPsByCondition(map),userService.findCount(),200);
    }
    @RequiredAuthorities({"系统管理员"})
    @PostMapping("/sys/user")
    public RestResponse addUser(@RequestBody Map<String,Object> map) {
        // 唯一性校验：phone 不允许重复
        Object phoneObj = map.get("phone");
        if (phoneObj != null && !String.valueOf(phoneObj).trim().isEmpty()){
            Map<String, Object> q = new java.util.HashMap<>();
            q.put("phone", String.valueOf(phoneObj));
            User existed = userMapper.findUserByCondition(q);
            if (existed != null){
                return new RestResponse().setStatus(409).setStatusInfo(new StatusInfo("手机号已存在，不能重复", "手机号已存在"));
            }
        }

        //对密码进行加密
        map.put("pwd",Md5.crypt(String.valueOf(map.get("pwd"))));

        // 确保设置默认的仓库ID，避免空指针异常
        if (!map.containsKey("depositoryId") || map.get("depositoryId") == null) {
            map.put("depositoryId", -1);
        }

        return CrudUtil.postHandle(userService.insertUser(map),1);
    }
    @RequiredAuthorities({"系统管理员"})
    @PutMapping("/sys/user")
    public RestResponse updateUser(@RequestBody Map<String,Object> map) {
        // 管理员编辑用户信息：不做手机号唯一性校验（新增时校验即可）
        if (map.containsKey("pwd") && map.get("pwd") != ""){
            // 对密码进行加密
            map.put("pwd", Md5.crypt(String.valueOf(map.get("pwd"))));
        }
        return CrudUtil.postHandle(userService.updateUser(map), 1);
    }
    @RequiredAuthorities({"系统管理员"})
    @DeleteMapping("/sys/user")
    public RestResponse deleteUser(@RequestBody Map<String,Object> map) {
        return deleteHandle(userService.deleteUserById(ObjectFormatUtil.toInteger(map.get("id"))),1);
    }
    @RequiredAuthorities({"系统管理员"})
    @DeleteMapping("/sys/users")
    public RestResponse deleteUsers(@RequestBody Map<String,Object> map) {
        if (map.containsKey("ids")){
            List<Integer> ids=(List<Integer>) map.get("ids");
            return CrudUtil.deleteHandle(userService.deleteUserByIds(ids),ids.size());
        }else {
            return CrudUtil.ID_MISS_RESPONSE;
        }
    }

    @PutMapping("/user")
    public RestResponse updateSelf(@RequestBody Map<String,Object> map, HttpServletRequest request) {
        UserToken userToken= (UserToken) request.getAttribute("userToken");
        map.put("id",userToken.getUser().getId());

        int affected = userService.updateUserNoSensitive(map);
        RestResponse resp = CrudUtil.postHandle(affected,1);
        // 同步刷新登录令牌中的用户信息，避免页面刷新后仍显示旧数据
        if (affected > 0) {
            com.dreamchaser.depository_manage.pojo.UserP fresh = userService.findUserPById(userToken.getUser().getId());
            if (fresh != null) {
                userToken.setUser(fresh);
            } else {
                // 回退：按提交的字段直接改写内存对象
                com.dreamchaser.depository_manage.pojo.UserP u = userToken.getUser();
                if (u != null) {
                    if (map.get("uname") != null) u.setUname(String.valueOf(map.get("uname")));
                    if (map.get("sex") != null) u.setSex(String.valueOf(map.get("sex")));
                    if (map.get("phone") != null) u.setPhone(String.valueOf(map.get("phone")));
                    if (map.get("entryDate") != null) u.setEntryDate(String.valueOf(map.get("entryDate")));
                }
            }
        }
        return resp;
    }
    @PutMapping("/checkOldEmail")
    public RestResponse checkOldEmail(@RequestBody Map<String,Object> map, HttpServletRequest request) {
        if (!map.containsKey("oldCode")){
            return CrudUtil.ID_MISS_RESPONSE;
        }
        UserToken userToken= (UserToken) request.getAttribute("userToken");
        if (checkCode(userToken.getPrincipal(),  map.get("oldCode").toString())){
            return new RestResponse("验证成功！");
        }else {
            //验证码错误
            return CrudUtil.CODE_ERROR;
        }
    }

    
    /**
     * 修改密码
     * @param map 包含旧密码和新密码
     * @param request HttpServletRequest
     * @return 修改结果
     */
    @PutMapping("/api/user/password")
    public RestResponse updatePassword(@RequestBody Map<String,Object> map, HttpServletRequest request) {
        // 检查参数
        if (!map.containsKey("oldPassword") || !map.containsKey("newPassword")) {
            return CrudUtil.ID_MISS_RESPONSE;
        }
        
        UserToken userToken = (UserToken) request.getAttribute("userToken");
        String oldPassword = String.valueOf(map.get("oldPassword"));
        String newPassword = String.valueOf(map.get("newPassword"));
        
        // 获取用户ID
        Integer userId = userToken.getUser().getId();
        
        // 通过userMapper查询完整用户信息，包括密码
        User user = userMapper.findUserById(userId);
        if (user == null) {
            return new RestResponse().setStatus(450).setStatusInfo(new StatusInfo("用户不存在", "用户不存在"));
        }
        
        // 验证旧密码是否正确
        String encryptedOldPassword = Md5.crypt(oldPassword);
        if (!user.getPwd().equals(encryptedOldPassword)) {
            return new RestResponse().setStatus(450).setStatusInfo(new StatusInfo("旧密码不正确，请重新输入", "旧密码错误"));
        }
        
        // 更新密码
        Map<String, Object> updateMap = new HashMap<>();
        updateMap.put("id", userId);
        updateMap.put("pwd", Md5.crypt(newPassword));
        
        int result = userService.updateUser(updateMap);
        return CrudUtil.putHandle(result, 1);
    }

    /**
     * 获取用户菜单权限
     * @param request HTTP请求对象
     * @return 根据用户权限返回对应的菜单配置
     */
    @GetMapping("/api/menu")
    public RestResponse getUserMenu(HttpServletRequest request) {
        UserToken userToken = (UserToken) request.getAttribute("userToken");
        if (userToken == null || userToken.getUser() == null) {
            return new RestResponse().setStatus(401).setStatusInfo(new StatusInfo("用户未登录", "用户未登录"));
        }

        String authority = userToken.getUser().getAuthority();
        Map<String, Object> menuData = generateMenuByAuthority(authority);

        return new RestResponse(menuData);
    }

    /**
     * 根据用户权限生成菜单配置
     * @param authority 用户权限等级
     * @return 菜单配置数据
     */
    private Map<String, Object> generateMenuByAuthority(String authority) {
        Map<String, Object> result = new HashMap<>();

        // 基础信息配置
        Map<String, Object> homeInfo = new HashMap<>();
        homeInfo.put("title", "首页");
        homeInfo.put("href", "/welcome");

        Map<String, Object> logoInfo = new HashMap<>();
        logoInfo.put("title", "Zdfmj");
        logoInfo.put("image", "static/images/logo.svg");
        logoInfo.put("href", "");

        result.put("homeInfo", homeInfo);
        result.put("logoInfo", logoInfo);

        // 根据权限生成菜单
        List<Map<String, Object>> menuInfo = new ArrayList<>();

        // 首页 - 所有用户都可以访问
        Map<String, Object> homeMenu = createMenuItem("首页", "/welcome", "fa fa-home", "_self");
        List<Map<String, Object>> homeChildren = new ArrayList<>();
        homeChildren.add(createMenuItem("系统概览", "/welcome", "fa fa-dashboard", "_self"));
        homeMenu.put("child", homeChildren);
        menuInfo.add(homeMenu);

        // 根据不同权限添加不同菜单
        switch (authority) {
            case "系统管理员":
                addAllMenus(menuInfo);
                break;
            case "仓管员":
                addWarehouseManagerMenus(menuInfo);
                break;
            case "审核人":
            case "审核员":
                addAuditorMenus(menuInfo);
                break;
            case "员工":
                addEmployeeMenus(menuInfo);
                break;
            case "游客":
            default:
                addGuestMenus(menuInfo);
                break;
        }

        result.put("menuInfo", menuInfo);
        return result;
    }

    /**
     * 创建菜单项
     */
    private Map<String, Object> createMenuItem(String title, String href, String icon, String target) {
        Map<String, Object> item = new HashMap<>();
        item.put("title", title);
        if (href != null) {
            item.put("href", href);
        }
        item.put("icon", icon);
        item.put("target", target);
        return item;
    }

    /**
     * 系统管理员 - 所有功能
     */
    private void addAllMenus(List<Map<String, Object>> menuInfo) {
        // 仓库管理（管理员版：申请管理指向“快速”页面）
        addWarehouseMenuForAdmin(menuInfo);
        // 个人工作台
        addPersonalWorkspaceMenu(menuInfo);
        // 系统管理
        addSystemManagementMenu(menuInfo);
        // 个人中心
        addPersonalCenterMenu(menuInfo);
    }

    /**
     * 仓库管理（管理员版）：申请管理下挂“快速入库/快速出库/快速转移”
     */
    private void addWarehouseMenuForAdmin(List<Map<String, Object>> menuInfo) {
        // 顶级：申请管理（管理员直通）
        Map<String, Object> applicationMenu = createMenuItem("申请管理", null, "fa fa-file-text", "_self");
        List<Map<String, Object>> applicationChildren = new ArrayList<>();
        applicationChildren.add(createMenuItem("入库申请", "/admin_fast_in", "fa fa-sign-in", "_self"));
        applicationChildren.add(createMenuItem("出库申请", "/admin_fast_out", "fa fa-sign-out", "_self"));
        applicationChildren.add(createMenuItem("转移申请", "/admin_fast_transfer", "fa fa-exchange", "_self"));
        applicationMenu.put("child", applicationChildren);
        menuInfo.add(applicationMenu);

        // 顶级：入库管理
        Map<String, Object> inboundMenu = createMenuItem("入库管理", null, "fa fa-download", "_self");
        List<Map<String, Object>> inboundChildren = new ArrayList<>();
        inboundChildren.add(createMenuItem("入库查询", "/table_in", "fa fa-search", "_self"));
        inboundChildren.add(createMenuItem("入库统计", "/chart_in", "fa fa-bar-chart", "_self"));
        inboundMenu.put("child", inboundChildren);
        menuInfo.add(inboundMenu);

        // 顶级：出库管理
        Map<String, Object> outboundMenu = createMenuItem("出库管理", null, "fa fa-upload", "_self");
        List<Map<String, Object>> outboundChildren = new ArrayList<>();
        outboundChildren.add(createMenuItem("出库查询", "/table_out", "fa fa-search", "_self"));
        outboundChildren.add(createMenuItem("出库统计", "/chart_out", "fa fa-pie-chart", "_self"));
        outboundMenu.put("child", outboundChildren);
        menuInfo.add(outboundMenu);

        // 顶级：库存管理
        Map<String, Object> stockMenu = createMenuItem("库存管理", null, "fa fa-cubes", "_self");
        List<Map<String, Object>> stockChildren = new ArrayList<>();
        stockChildren.add(createMenuItem("库存查询", "/table_stock", "fa fa-search", "_self"));
        stockChildren.add(createMenuItem("库存统计", "/chart_stock", "fa fa-line-chart", "_self"));
        stockMenu.put("child", stockChildren);
        menuInfo.add(stockMenu);

        // 顶级：基础设置
        Map<String, Object> settingsMenu = createMenuItem("基础设置", null, "fa fa-cog", "_self");
        List<Map<String, Object>> settingsChildren = new ArrayList<>();
        settingsChildren.add(createMenuItem("材料分类", "/materialType_add", "fa fa-tags", "_self"));
        settingsChildren.add(createMenuItem("仓库设置", "/depository_add", "fa fa-building", "_self"));
        settingsMenu.put("child", settingsChildren);
        menuInfo.add(settingsMenu);
    }

    /**
     * 仓管员菜单
     */
    private void addWarehouseManagerMenus(List<Map<String, Object>> menuInfo) {
        // 仓库管理
        addWarehouseMenu(menuInfo);
        // 公告通知
        Map<String, Object> noticeMenu = createMenuItem("公告通知", "/notice_list", "fa fa-bell", "_self");
        List<Map<String, Object>> noticeChildren = new ArrayList<>();
        noticeChildren.add(createMenuItem("公告列表", "/notice_list", "fa fa-list", "_self"));
        noticeMenu.put("child", noticeChildren);
        menuInfo.add(noticeMenu);
        // 个人工作台
        addPersonalWorkspaceMenu(menuInfo);
        // 个人中心
        addPersonalCenterMenu(menuInfo);
    }

    /**
     * 审核员菜单
     */
    private void addAuditorMenus(List<Map<String, Object>> menuInfo) {
        // 仅保留“查询统计”目录（不包含申请入口，不展示“仓库管理”外层）
        Map<String, Object> qsMenu = createMenuItem("查询统计", null, "fa fa-search", "_self");
        List<Map<String, Object>> qsChildren = new ArrayList<>();
        // 查询
        qsChildren.add(createMenuItem("入库查询", "/table_in", "fa fa-search", "_self"));
        qsChildren.add(createMenuItem("出库查询", "/table_out", "fa fa-search", "_self"));
        qsChildren.add(createMenuItem("库存查询", "/table_stock", "fa fa-search", "_self"));
        // 统计
        qsChildren.add(createMenuItem("入库统计", "/chart_in", "fa fa-bar-chart", "_self"));
        qsChildren.add(createMenuItem("出库统计", "/chart_out", "fa fa-pie-chart", "_self"));
        qsChildren.add(createMenuItem("库存统计", "/chart_stock", "fa fa-line-chart", "_self"));
        qsMenu.put("child", qsChildren);
        menuInfo.add(qsMenu);

        // 新增：公告通知
        Map<String, Object> noticeMenu = createMenuItem("公告通知", "/notice_list", "fa fa-bell", "_self");
        List<Map<String, Object>> noticeChildren = new ArrayList<>();
        noticeChildren.add(createMenuItem("公告列表", "/notice_list", "fa fa-list", "_self"));
        noticeMenu.put("child", noticeChildren);
        menuInfo.add(noticeMenu);

        // 可保留：个人工作台/个人中心
        addPersonalWorkspaceMenu(menuInfo);
        addPersonalCenterMenu(menuInfo);
    }

    /**
     * 员工菜单
     */
    private void addEmployeeMenus(List<Map<String, Object>> menuInfo) {
        // 仓库管理（仅申请和查询功能）
        Map<String, Object> warehouseMenu = createMenuItem("仓库管理", null, "fa fa-warehouse", "_self");
        List<Map<String, Object>> warehouseChildren = new ArrayList<>();

        // 申请管理
        Map<String, Object> applicationMenu = createMenuItem("申请管理", null, "fa fa-file-text", "_self");
        List<Map<String, Object>> applicationChildren = new ArrayList<>();
        applicationChildren.add(createMenuItem("入库申请", "/application_in", "fa fa-sign-in", "_self"));
        applicationChildren.add(createMenuItem("出库申请", "/application_out", "fa fa-sign-out", "_self"));
        applicationChildren.add(createMenuItem("转移申请", "/application_transfer", "fa fa-exchange", "_self"));
        applicationMenu.put("child", applicationChildren);
        warehouseChildren.add(applicationMenu);

        // 查询功能
        warehouseChildren.add(createQueryMenus());

        warehouseMenu.put("child", warehouseChildren);
        menuInfo.add(warehouseMenu);

        // 个人工作台
        addPersonalWorkspaceMenu(menuInfo);
        // 个人中心
        addPersonalCenterMenu(menuInfo);
    }

    /**
     * 游客菜单
     */
    private void addGuestMenus(List<Map<String, Object>> menuInfo) {
        // 仅可视化功能
        Map<String, Object> visualMenu = createMenuItem("数据可视化", null, "fa fa-bar-chart", "_self");
        List<Map<String, Object>> visualChildren = new ArrayList<>();
        visualChildren.add(createMenuItem("入库可视化", "/chart_in", "fa fa-bar-chart", "_self"));
        visualChildren.add(createMenuItem("出库可视化", "/chart_out", "fa fa-pie-chart", "_self"));
        visualChildren.add(createMenuItem("库存可视化", "/chart_stock", "fa fa-line-chart", "_self"));
        visualMenu.put("child", visualChildren);
        menuInfo.add(visualMenu);

        // 个人中心
        addPersonalCenterMenu(menuInfo);
    }

    /**
     * 将生成的令牌拿去认证，如果认证成功则返回带有token凭证响应，否则返回用户密码错误的响应
     * @param userToken 未认证的令牌
     * @return restResponse 如果认证成功则返回带有token凭证响应，否则返回用户密码错误的响应
     */
    private RestResponse login(UserToken userToken) {
        String token=loginRealms.authenticate(userToken);
        if (token!=null){
            return new RestResponse(token);
        }else {
            return CrudUtil.NOT_EXIST_USER_OR_ERROR_PWD_RESPONSE;
        }
    }

    /**
     * 用于注册用户的方法，主要为号码验证和邮箱验证提供验证码核对的服务
     * @param principal 认证主体
     * @param code 验证码
     * @return 是否验证通过
     */
    private boolean checkCode(String principal,String code){
        if (code!=null){
            VerificationCode verificationCode=VerificationCodePool.getCode(principal);
            if (verificationCode!=null){
                return code.equals(verificationCode.getCode());
            }
        }
        return false;
    }



    /**
     * 发送手机短信验证码
     * @param phone 手机号
     * @param code 验证码
     */
    private void sendSMS(String phone, String code) {
        try {
            // 这里使用模拟发送，实际项目中需要接入真实的短信服务商
            // 如阿里云短信、腾讯云短信、华为云短信等
            System.out.println("=== 模拟发送短信验证码 ===");
            System.out.println("手机号: " + phone);
            System.out.println("验证码: " + code);
            System.out.println("内容: 【智能仓库管理系统】您的验证码是：" + code + "，5分钟内有效，请勿泄露给他人。");
            System.out.println("========================");

            // 模拟短信发送延迟
            Thread.sleep(100);

            // TODO: 在实际项目中，这里应该调用真实的短信服务API
            // 例如：
            // SmsClient smsClient = new SmsClient();
            // smsClient.sendSms(phone, "您的验证码是：" + code + "，5分钟内有效，请勿泄露给他人。");

        } catch (Exception e) {
            throw new MyException("短信发送失败: " + e.getMessage());
        }
    }

    /**
     * 添加仓库管理菜单
     */
    private void addWarehouseMenu(List<Map<String, Object>> menuInfo) {
        Map<String, Object> warehouseMenu = createMenuItem("仓库管理", null, "fa fa-warehouse", "_self");
        List<Map<String, Object>> warehouseChildren = new ArrayList<>();

        // 申请管理
        Map<String, Object> applicationMenu = createMenuItem("申请管理", null, "fa fa-file-text", "_self");
        List<Map<String, Object>> applicationChildren = new ArrayList<>();
        applicationChildren.add(createMenuItem("入库申请", "/application_in", "fa fa-sign-in", "_self"));
        applicationChildren.add(createMenuItem("出库申请", "/application_out", "fa fa-sign-out", "_self"));
        applicationChildren.add(createMenuItem("转移申请", "/application_transfer", "fa fa-exchange", "_self"));
        applicationMenu.put("child", applicationChildren);
        warehouseChildren.add(applicationMenu);

        // 入库管理
        Map<String, Object> inboundMenu = createMenuItem("入库管理", null, "fa fa-download", "_self");
        List<Map<String, Object>> inboundChildren = new ArrayList<>();
        inboundChildren.add(createMenuItem("入库查询", "/table_in", "fa fa-search", "_self"));
        inboundChildren.add(createMenuItem("入库统计", "/chart_in", "fa fa-bar-chart", "_self"));
        inboundMenu.put("child", inboundChildren);
        warehouseChildren.add(inboundMenu);

        // 出库管理
        Map<String, Object> outboundMenu = createMenuItem("出库管理", null, "fa fa-upload", "_self");
        List<Map<String, Object>> outboundChildren = new ArrayList<>();
        outboundChildren.add(createMenuItem("出库查询", "/table_out", "fa fa-search", "_self"));
        outboundChildren.add(createMenuItem("出库统计", "/chart_out", "fa fa-pie-chart", "_self"));
        outboundMenu.put("child", outboundChildren);
        warehouseChildren.add(outboundMenu);

        // 库存管理
        Map<String, Object> stockMenu = createMenuItem("库存管理", null, "fa fa-cubes", "_self");
        List<Map<String, Object>> stockChildren = new ArrayList<>();
        stockChildren.add(createMenuItem("库存查询", "/table_stock", "fa fa-search", "_self"));
        stockChildren.add(createMenuItem("库存统计", "/chart_stock", "fa fa-line-chart", "_self"));
        stockMenu.put("child", stockChildren);
        warehouseChildren.add(stockMenu);

        // 基础设置
        Map<String, Object> settingsMenu = createMenuItem("基础设置", null, "fa fa-cog", "_self");
        List<Map<String, Object>> settingsChildren = new ArrayList<>();
        settingsChildren.add(createMenuItem("材料分类", "/materialType_add", "fa fa-tags", "_self"));
        settingsChildren.add(createMenuItem("仓库设置", "/depository_add", "fa fa-building", "_self"));
        settingsMenu.put("child", settingsChildren);
        warehouseChildren.add(settingsMenu);

        warehouseMenu.put("child", warehouseChildren);
        menuInfo.add(warehouseMenu);
    }

    /**
     * 添加个人工作台菜单
     */
    private void addPersonalWorkspaceMenu(List<Map<String, Object>> menuInfo) {
        Map<String, Object> workspaceMenu = createMenuItem("个人工作台", null, "fa fa-user", "_self");
        List<Map<String, Object>> workspaceChildren = new ArrayList<>();
        workspaceChildren.add(createMenuItem("我的任务", "/my_task", "fa fa-tasks", "_self"));
        workspaceChildren.add(createMenuItem("我的申请", "/my_apply", "fa fa-paper-plane", "_self"));
        workspaceMenu.put("child", workspaceChildren);
        menuInfo.add(workspaceMenu);
    }

    /**
     * 添加系统管理菜单
     */
    private void addSystemManagementMenu(List<Map<String, Object>> menuInfo) {
        Map<String, Object> systemMenu = createMenuItem("系统管理", null, "fa fa-cogs", "_self");
        List<Map<String, Object>> systemChildren = new ArrayList<>();
        systemChildren.add(createMenuItem("人员管理", "/table_user", "fa fa-users", "_self"));
        systemChildren.add(createMenuItem("公告管理", "/notice_edit", "fa fa-bullhorn", "_self"));
        // 新增：公告记录
        systemChildren.add(createMenuItem("公告记录", "/notice_list", "fa fa-list", "_self"));
        systemMenu.put("child", systemChildren);
        menuInfo.add(systemMenu);
    }

    /**
     * 添加个人中心菜单
     */
    private void addPersonalCenterMenu(List<Map<String, Object>> menuInfo) {
        Map<String, Object> personalMenu = createMenuItem("个人中心", "/account_look", "fa fa-user-circle", "_self");
        List<Map<String, Object>> personalChildren = new ArrayList<>();
        personalChildren.add(createMenuItem("个人信息", "/account_look", "fa fa-id-card", "_self"));
        personalMenu.put("child", personalChildren);
        menuInfo.add(personalMenu);
    }

    /**
     * 创建查询菜单
     */
    private Map<String, Object> createQueryMenus() {
        Map<String, Object> queryMenu = createMenuItem("查询统计", null, "fa fa-search", "_self");
        List<Map<String, Object>> queryChildren = new ArrayList<>();
        queryChildren.add(createMenuItem("入库查询", "/table_in", "fa fa-search", "_self"));
        queryChildren.add(createMenuItem("出库查询", "/table_out", "fa fa-search", "_self"));
        queryChildren.add(createMenuItem("库存查询", "/table_stock", "fa fa-search", "_self"));
        queryMenu.put("child", queryChildren);
        return queryMenu;
    }

}
