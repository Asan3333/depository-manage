package com.dreamchaser.depository_manage.exceptionHandler;

import com.dreamchaser.depository_manage.exception.MyException;
import com.dreamchaser.depository_manage.pojo.RestResponse;
import com.dreamchaser.depository_manage.pojo.StatusInfo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;


/**
 * 全局异常捕捉处理
 * @author 金昊霖
 */
@ControllerAdvice
@Slf4j
public class CustomExceptionHandler {

    @ResponseBody
    @ExceptionHandler(value = MyException.class)
    public RestResponse errorHandler(MyException e) {
        log.error("自定义异常: {}", e.getMsg(), e);
        return new RestResponse(null, e.getCode(), new StatusInfo(e.getMsg(), e.getMsg()));
    }

    @ResponseBody
    @ExceptionHandler(value = Exception.class)
    public RestResponse generalErrorHandler(Exception e) {
        log.error("系统异常: {}", e.getMessage(), e);
        return new RestResponse(null, 500, new StatusInfo("系统内部错误", "系统内部错误"));
    }

}


