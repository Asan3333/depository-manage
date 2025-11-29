package com.dreamchaser.depository_manage.intercepter;

import com.dreamchaser.depository_manage.exception.MyException;
import com.dreamchaser.depository_manage.security.annotation.RequiredAuthorities;
import com.dreamchaser.depository_manage.security.pool.AuthenticationTokenPool;
import com.dreamchaser.depository_manage.security.bean.UserToken;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.handler.HandlerInterceptorAdapter;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * 认证拦截器，如果请求头中有相应凭证则放行，否则拦截返回认证失效错误
 * @author 金昊霖
 */
@Slf4j
@Component
public class UserInterceptor extends HandlerInterceptorAdapter {

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response, Object handler) throws MyException {

        // 放行预检请求
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String token = null;
        Cookie[] cookies=request.getCookies();
        if (cookies!=null){
            for (Cookie c:cookies){
                if (c.getName().equals("token")){
                    token=c.getValue();
                    break;
                }
            }
        }
        // 如果是访问logout则删除对应的令牌
        if ("/logout".equals(request.getServletPath())){
            AuthenticationTokenPool.removeToken(token);
            return true;
        }
        UserToken userToken = null;
        if (token!=null){
            userToken = AuthenticationTokenPool.getToken(token);
        }

        // 鉴权：允许匿名访问的路径在 WebMvcConfig 中统一放行
        if (userToken!=null){
            request.setAttribute("userToken", userToken);
            // 进一步检查是否有 RequiredAuthorities 注解要求的角色
            if (handler instanceof HandlerMethod){
                HandlerMethod handlerMethod = (HandlerMethod) handler;
                Method method = handlerMethod.getMethod();
                RequiredAuthorities methodAnno = method.getAnnotation(RequiredAuthorities.class);
                RequiredAuthorities classAnno = handlerMethod.getBeanType().getAnnotation(RequiredAuthorities.class);
                String[] required = methodAnno!=null ? methodAnno.value() : (classAnno!=null ? classAnno.value() : null);
                if (required!=null && required.length>0){
                    String userAuthority = userToken.getUser()!=null ? userToken.getUser().getAuthority() : null;
                    if (userAuthority==null || Arrays.stream(required).noneMatch(r -> r.equals(userAuthority))){
                        return writeJson(response, 403, "无权限访问");
                    }
                }
            }
            return true;
        } else {
            // 未登录：API 返回 401，页面重定向至登录
            if (isApiRequest(request)){
                return writeJson(response, 401, "未登录或登录已过期");
            } else {
            try {
                response.sendRedirect("/login");
            } catch (IOException e) {
                    log.error("redirect to /login error", e);
            }
            return false;
        }
        }
    }

    private boolean isApiRequest(HttpServletRequest request){
        String uri = request.getRequestURI();
        if (uri != null && uri.startsWith("/api/")) return true;
        String accept = request.getHeader("Accept");
        if (accept != null && accept.contains("application/json")) return true;
        String xrw = request.getHeader("X-Requested-With");
        return xrw != null && "XMLHttpRequest".equalsIgnoreCase(xrw);
    }

    private boolean writeJson(HttpServletResponse response, int status, String message){
        try {
            response.setStatus(status);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            String json = String.format("{\"data\":\"\",\"status\":%d,\"statusInfo\":{\"info\":\"%s\",\"title\":\"%s\"}}", status, message, message);
            response.getOutputStream().write(json.getBytes(StandardCharsets.UTF_8));
            response.getOutputStream().flush();
        } catch (IOException e) {
            log.error("writeJson error", e);
        }
        return false;
    }
}
