package com.dreamchaser.depository_manage.controller;

import com.dreamchaser.depository_manage.exception.MyException;
import com.dreamchaser.depository_manage.pojo.DepositoryRecordP;
import com.dreamchaser.depository_manage.security.bean.UserToken;
import com.dreamchaser.depository_manage.service.DepositoryRecordService;
import com.dreamchaser.depository_manage.service.DepositoryService;
import com.dreamchaser.depository_manage.service.NoticeService;
import com.dreamchaser.depository_manage.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.ModelAndView;

import javax.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.Map;

import com.dreamchaser.depository_manage.security.annotation.RequiredAuthorities;

/**
 * 专门用来展示页面的controller
 *
 * @author Dreamchaser
 */
@Controller
public class PageController {

    @Autowired
    private DepositoryService depositoryService;
    @Autowired
    private UserService userService;
    @Autowired
    private DepositoryRecordService depositoryRecordService;
    @Autowired
    private NoticeService noticeService;

    @GetMapping("/login")
    public String login() {
        return "pages/user/login";
    }

    @GetMapping("/index")
    public ModelAndView index(HttpServletRequest request) {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("index");

        // 获取当前用户信息
        UserToken userToken = (UserToken) request.getAttribute("userToken");
        if (userToken != null && userToken.getUser() != null) {
            mv.addObject("currentUser", userToken.getUser());
            mv.addObject("userAuthority", userToken.getUser().getAuthority());
        } else {
            mv.addObject("currentUser", null);
            mv.addObject("userAuthority", "游客");
        }

        return mv;
    }

    @GetMapping("/register")
    public String register() {
        return "pages/user/register";
    }

    @GetMapping("/welcome")
    public ModelAndView welcome(HttpServletRequest request) {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/other/welcome");
        Map<String, Object> map = new HashMap<String, Object>(2) {
            {
                put("beigin", 0);
                put("size",6);
            }
        };
        mv.addObject("notices", noticeService.findNoticeByCondition(map));

        // 获取当前用户权限信息
        UserToken userToken = (UserToken) request.getAttribute("userToken");
        if (userToken != null && userToken.getUser() != null) {
            mv.addObject("userAuthority", userToken.getUser().getAuthority());
            mv.addObject("currentUser", userToken.getUser());
        } else {
            mv.addObject("userAuthority", "游客");
            mv.addObject("currentUser", null);
        }

        return mv;
    }

    @GetMapping("/depository_add")
    public String depository_add() {
        return "pages/other/depository_add";
    }

    @GetMapping("/materialType_add")
    public String materialType_add() {
        return "pages/other/materialType_add";
    }

    @GetMapping("/application_in")
    @RequiredAuthorities({"系统管理员","仓管员","员工"})
    public ModelAndView application_in() {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/application/application-in");
        mv.addObject("depositories", depositoryService.findDepositoryAll());
        mv.addObject("reviewers", userService.findReviewers());
        return mv;
    }
    @GetMapping("/admin_fast_in")
    @RequiredAuthorities({"系统管理员"})
    public ModelAndView admin_fast_in() {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/application/admin-fast-in");
        mv.addObject("depositories", depositoryService.findDepositoryAll());
        return mv;
    }

    @GetMapping("/application_out")
    @RequiredAuthorities({"系统管理员","仓管员","员工"})
    public ModelAndView application_out() {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/application/application-out");
        mv.addObject("depositories", depositoryService.findDepositoryAll());
        mv.addObject("reviewers", userService.findReviewers());
        return mv;
    }
    @GetMapping("/admin_fast_out")
    @RequiredAuthorities({"系统管理员"})
    public ModelAndView admin_fast_out() {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/application/admin-fast-out");
        mv.addObject("depositories", depositoryService.findDepositoryAll());
        return mv;
    }

    @GetMapping("/application_transfer")
    @RequiredAuthorities({"系统管理员","仓管员","员工"})
    public ModelAndView application_transfer() {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/application/application-transfer");
        mv.addObject("depositories", depositoryService.findDepositoryAll());
        mv.addObject("reviewers", userService.findReviewers());
        return mv;
    }
    @GetMapping("/admin_fast_transfer")
    @RequiredAuthorities({"系统管理员"})
    public ModelAndView admin_fast_transfer() {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/application/admin-fast-transfer");
        mv.addObject("depositories", depositoryService.findDepositoryAll());
        return mv;
    }

    @GetMapping("/table_in")
    public ModelAndView table_in() {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/depository/table-in");
        mv.addObject("depositories", depositoryService.findDepositoryAll());
        return mv;
    }

    @GetMapping("/table_out")
    public ModelAndView table_out() {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/depository/table-out");
        mv.addObject("depositories", depositoryService.findDepositoryAll());
        return mv;
    }

    @GetMapping("/table_user")
    public ModelAndView table_user() {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/user/table-user");
        mv.addObject("depositories", depositoryService.findDepositoryAll());
        return mv;
    }

    @GetMapping("/table_stock")
    public ModelAndView table_stock() {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/depository/table-stock");
        mv.addObject("depositories", depositoryService.findDepositoryAll());
        return mv;
    }

    @GetMapping("/my_task")
    public String my_task() {
        return "pages/application/my-task";
    }

    @GetMapping("/my_apply")
    public String my_apply() {
        return "pages/application/my-apply";
    }

    @GetMapping("/notice_edit")
    public String notice_edit() {
        return "pages/other/notice-edit";
    }

    @GetMapping("/notice_list")
    public String notice_list() {
        return "pages/other/notice-list";
    }

    @GetMapping("/notice_detail")
    public String notice_detail() {
        return "pages/other/notice-detail";
    }

    @GetMapping("/chart_in")
    public ModelAndView chart_in() {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/chart/chart-in");
        mv.addObject("depositories", depositoryService.findDepositoryAll());
        return mv;
    }

    @GetMapping("/chart_out")
    public ModelAndView chart_out() {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/chart/chart-out");
        mv.addObject("depositories", depositoryService.findDepositoryAll());
        return mv;
    }

    @GetMapping("/chart_stock")
    public ModelAndView chart_stock() {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/chart/chart-stock");
        mv.addObject("depositories", depositoryService.findDepositoryAll());
        return mv;
    }

    @GetMapping("/user_password")
    public String user_password() {
        return "pages/user/user-password";
    }

    @GetMapping("/user_add")
    public ModelAndView user_add() {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/user/user-add");
        mv.addObject("depositories", depositoryService.findDepositoryAll());
        return mv;
    }

    @GetMapping("/user_edit")
    public ModelAndView user_edit(Integer id) {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/user/user-edit");
        mv.addObject("depositories", depositoryService.findDepositoryAll());
        mv.addObject("user", userService.findUserPById(id));
        return mv;
    }

    @GetMapping("/form_step_look")
    public ModelAndView form_step_look(Integer id) {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/application/form-step-look");
        if (id != null) {
            mv.addObject("record", depositoryRecordService.findDepositoryRecordById(id));
        } else {
            throw new MyException("缺少必要参数！");
        }
        return mv;
    }

    @GetMapping("/application_review")
    public ModelAndView application_review(Integer id) {
        ModelAndView mv = new ModelAndView();
        mv.setViewName("pages/application/application-review");
        DepositoryRecordP recordP = depositoryRecordService.findDepositoryRecordById(id);
        mv.addObject("record", recordP);
        mv.addObject("checkers", userService.findUsersByDepositoryId(recordP.getDepositoryId()));
        return mv;
    }

    @GetMapping("/account_look")
    public ModelAndView account_look(Integer id, HttpServletRequest request) {
        ModelAndView mv = new ModelAndView();
        UserToken userToken = (UserToken) request.getAttribute("userToken");
        if (userToken != null && userToken.getUser() != null) {
            // 检查是否为游客权限
            if ("游客".equals(userToken.getUser().getAuthority())) {
                mv.setViewName("pages/user/guest-profile");
            } else {
                mv.setViewName("pages/user/account-look");
            }
            mv.addObject("user", userToken.getUser());
        } else {
            // 如果没有用户信息，显示游客页面
            mv.setViewName("pages/user/guest-profile");
        }
        return mv;
    }


}
