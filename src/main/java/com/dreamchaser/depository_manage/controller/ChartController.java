package com.dreamchaser.depository_manage.controller;

import com.dreamchaser.depository_manage.entity.Depository;
import com.dreamchaser.depository_manage.entity.Material;
import com.dreamchaser.depository_manage.entity.DepositoryRecord;
import com.dreamchaser.depository_manage.pojo.RestResponse;
import com.dreamchaser.depository_manage.pojo.StatusInfo;
import com.dreamchaser.depository_manage.service.DepositoryService;
import com.dreamchaser.depository_manage.service.MaterialService;
import com.dreamchaser.depository_manage.service.DepositoryRecordService;
import com.dreamchaser.depository_manage.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 图表数据API控制器 - 基于真实数据库数据实时同步
 */
@Slf4j
@RestController
@RequestMapping("/api/chart")
public class ChartController {

    @Autowired
    private DepositoryService depositoryService;
    
    @Autowired
    private MaterialService materialService;
    
    @Autowired
    private DepositoryRecordService depositoryRecordService;
    
    @Autowired
    private UserService userService;

    /**
     * 获取真实的概览数据 - 与数据库实时同步
     */
    @GetMapping("/overview")
    public RestResponse getOverviewData() {
        log.info("=== 概览数据API调用开始 ===");
        try {
            Map<String, Object> data = new HashMap<>();
            
            // 1. 仓库数量
            List<Depository> depositories = Optional.ofNullable(depositoryService.findDepositoryAll()).orElse(Collections.emptyList());
            int depositoryCount = depositories.size();
            
            // 2. 总库存价值 = sum(material.quantity * material.price[单价])
            List<Material> materials = Optional.ofNullable(materialService.findMaterialAll()).orElse(Collections.emptyList());
            double totalValue = 0.0;
            for (Material m : materials){
                if (m == null) continue;
                double qty = m.getQuantity()!=null ? m.getQuantity() : 0.0;
                double unit = m.getPrice()!=null ? m.getPrice() : 0.0;
                totalValue += qty * unit;
            }
            totalValue = Math.round(totalValue);

            // 3. 操作记录（按 check_time 统计已完成）
            List<DepositoryRecord> records = Optional.ofNullable(depositoryRecordService.findDepositoryRecordAll()).orElse(Collections.emptyList());
            Calendar cal = Calendar.getInstance();
            Date now = cal.getTime();
            cal.set(Calendar.HOUR_OF_DAY,0); cal.set(Calendar.MINUTE,0); cal.set(Calendar.SECOND,0); cal.set(Calendar.MILLISECOND,0);
            Date startOfToday = cal.getTime();
            cal.set(Calendar.DAY_OF_MONTH,1); Date startOfMonth = cal.getTime();

            int todayRecords = (int) records.stream()
                    .filter(r -> r != null && r.getCheckTime() != null && !r.getCheckTime().before(startOfToday))
                    .count();
            int monthRecords = (int) records.stream()
                    .filter(r -> r != null && r.getCheckTime() != null && !r.getCheckTime().before(startOfMonth))
                    .count();
            
            data.put("depositoryCount", depositoryCount);
            data.put("totalValue", totalValue);
            data.put("todayRecords", todayRecords);
            data.put("monthRecords", monthRecords);
            
            StatusInfo statusInfo = new StatusInfo();
            statusInfo.setMessage("success");
            return new RestResponse(data, 200, statusInfo);
        } catch (Exception e) {
            log.error("=== 概览数据API调用异常 ===", e);
            StatusInfo statusInfo = new StatusInfo();
            statusInfo.setMessage("获取数据失败：" + e.getMessage());
            return new RestResponse(null, 500, statusInfo);
        }
    }

    /**
     * 获取仓库库存分布数据 - 实时同步
     */
    @GetMapping("/stock-distribution")
    public RestResponse getStockDistribution() {
        log.info("=== 库存分布数据API调用开始 ===");
        try {
            List<Map<String, Object>> stockData = new ArrayList<>();
            
            List<Material> materials = Optional.ofNullable(materialService.findMaterialAll()).orElse(Collections.emptyList());
            Map<Integer, String> depositoryNames = new HashMap<>();
            List<Depository> depositories = Optional.ofNullable(depositoryService.findDepositoryAll()).orElse(Collections.emptyList());
                for (Depository dep : depositories) {
                    depositoryNames.put(dep.getId(), dep.getDname());
            }
            Map<Integer, Double> depositoryValues = new HashMap<>();
            Map<Integer, Integer> depositoryQuantities = new HashMap<>();
                for (Material material : materials) {
                if (material == null) continue;
                        Integer depId = material.getDepositoryId();
                        if (depId != null && depositoryNames.containsKey(depId)) {
                    double unit = material.getPrice() != null ? material.getPrice() : 0.0; // 单价
                    double qty = material.getQuantity() != null ? material.getQuantity() : 0.0;
                    double value = unit * qty;
                    depositoryValues.put(depId, depositoryValues.getOrDefault(depId, 0.0) + value);
                    depositoryQuantities.put(depId, depositoryQuantities.getOrDefault(depId, 0) + (int)Math.round(qty));
                        }
                    }
            for (Map.Entry<Integer, String> entry : depositoryNames.entrySet()) {
                Integer depId = entry.getKey();
                String depName = entry.getValue();
                Map<String, Object> item = new HashMap<>();
                item.put("name", depName);
                item.put("value", Math.round(depositoryValues.getOrDefault(depId, 0.0)));
                item.put("quantity", depositoryQuantities.getOrDefault(depId, 0));
                stockData.add(item);
            }
            StatusInfo statusInfo = new StatusInfo();
            statusInfo.setMessage("success");
            return new RestResponse(stockData, 200, statusInfo);
        } catch (Exception e) {
            log.error("=== 库存分布数据API调用异常 ===", e);
            StatusInfo statusInfo = new StatusInfo();
            statusInfo.setMessage("获取库存分布失败：" + e.getMessage());
            return new RestResponse(null, 500, statusInfo);
        }
    }

    /**
     * 获取入库统计数据 - 实时同步（支持按仓库过滤）
     */
    @GetMapping("/inbound-stats")
    public RestResponse getInboundStats(@RequestParam(value = "depositoryId", required = false) Integer depositoryId) {
        log.info("=== 入库统计数据API调用开始 === depositoryId={}", depositoryId);
        try {
            Map<String, Object> result = new HashMap<>();
            
            List<DepositoryRecord> records = Optional.ofNullable(depositoryRecordService.findDepositoryRecordAll()).orElse(Collections.emptyList());
            // 仅统计已入库
            records = records.stream()
                    .filter(r -> r != null && Objects.equals(r.getType(), 1) && "已入库".equals(r.getState()))
                    .filter(r -> depositoryId == null || Objects.equals(r.getDepositoryId(), depositoryId))
                        .collect(Collectors.toList());
            
            // 最近7天（按 check_time）
            Calendar cal = Calendar.getInstance();
            Date end = cal.getTime();
            List<Map<String, Object>> dailyData = new ArrayList<>();
            String[] days = {"周一","周二","周三","周四","周五","周六","周日"};
            for (int i=6;i>=0;i--) {
                cal.setTime(end);
                cal.add(Calendar.DAY_OF_MONTH, -i);
                Date start = startOfDay(cal.getTime());
                Date stop  = endOfDay(cal.getTime());
                double qty = 0.0; double value = 0.0;
                for (DepositoryRecord r : records){
                    Date t = r.getCheckTime();
                    if (t != null && !t.before(start) && !t.after(stop)){
                        double q = r.getQuantity()!=null?r.getQuantity():0.0;
                        double unit = r.getPrice()!=null?r.getPrice():0.0; // 单价
                        qty += q;
                        value += unit * q;
                    }
                }
                Map<String,Object> dayData = new HashMap<>();
                dayData.put("day", days[(7 - i - 1 + 7) % 7]);
                dayData.put("count", qty); // 用于柱状图的“入库数量”
                dayData.put("value", Math.round(value));
                dailyData.add(dayData);
            }
            
            // 按仓库汇总
            Map<Integer, Map<String,Object>> depStats = new LinkedHashMap<>();
            Map<Integer, String> depNames = depositoryService.findDepositoryAll().stream()
                    .collect(Collectors.toMap(Depository::getId, Depository::getDname));
            for (DepositoryRecord r : records){
                Integer depId = r.getDepositoryId();
                if (depId == null) continue;
                Map<String,Object> m = depStats.computeIfAbsent(depId, k -> {
                    Map<String,Object> x = new HashMap<>();
                    x.put("name", depNames.getOrDefault(k, "仓库"+k));
                    x.put("inboundCount", 0.0);   // 数量累计
                    x.put("inboundValue", 0.0);   // 金额累计
                    return x;
                });
                double q = r.getQuantity()!=null?r.getQuantity():0.0;
                double unit = r.getPrice()!=null?r.getPrice():0.0;
                m.put("inboundCount", ((Double)m.get("inboundCount")) + q);
                m.put("inboundValue", ((Double)m.get("inboundValue")) + unit * q);
            }
            List<Map<String,Object>> depositoryStats = new ArrayList<>(depStats.values());

            double totalInboundQtyToday = records.stream()
                    .filter(r -> isToday(r.getCheckTime()))
                    .mapToDouble(r -> r.getQuantity()!=null?r.getQuantity():0.0)
                    .sum();
            double totalValueToday = records.stream()
                    .filter(r -> isToday(r.getCheckTime()))
                    .mapToDouble(r -> (r.getPrice()!=null?r.getPrice():0.0) * (r.getQuantity()!=null?r.getQuantity():0.0))
                    .sum();
            
            result.put("dailyStats", dailyData);
            result.put("depositoryStats", depositoryStats);
            result.put("totalInboundToday", totalInboundQtyToday);
            result.put("totalValueToday", Math.round(totalValueToday));
            
            StatusInfo statusInfo = new StatusInfo();
            statusInfo.setMessage("success");
            return new RestResponse(result, 200, statusInfo);
        } catch (Exception e) {
            log.error("=== 入库统计数据API调用异常 ===", e);
            StatusInfo statusInfo = new StatusInfo();
            statusInfo.setMessage("获取入库统计失败：" + e.getMessage());
            return new RestResponse(null, 500, statusInfo);
        }
    }

    /**
     * 获取出库统计数据 - 实时同步（支持按仓库过滤）
     */
    @GetMapping("/outbound-stats")
    public RestResponse getOutboundStats(@RequestParam(value = "depositoryId", required = false) Integer depositoryId) {
        log.info("=== 出库统计数据API调用开始 === depositoryId={}", depositoryId);
        try {
            Map<String, Object> result = new HashMap<>();
            
            List<DepositoryRecord> records = Optional.ofNullable(depositoryRecordService.findDepositoryRecordAll()).orElse(Collections.emptyList());
            // 仅统计已出库
            records = records.stream()
                    .filter(r -> r != null && !Objects.equals(r.getType(), 1) && "已出库".equals(r.getState()))
                    .filter(r -> depositoryId == null || Objects.equals(r.getDepositoryId(), depositoryId))
                    .collect(Collectors.toList());

            // 最近7天
            Calendar cal = Calendar.getInstance();
            Date end = cal.getTime();
            List<Map<String, Object>> dailyData = new ArrayList<>();
            String[] days = {"周一","周二","周三","周四","周五","周六","周日"};
            for (int i=6;i>=0;i--) {
                cal.setTime(end);
                cal.add(Calendar.DAY_OF_MONTH, -i);
                Date start = startOfDay(cal.getTime());
                Date stop  = endOfDay(cal.getTime());
                double qty = 0.0; double value = 0.0;
                for (DepositoryRecord r : records){
                    Date t = r.getCheckTime();
                    if (t != null && !t.before(start) && !t.after(stop)){
                        double q = r.getQuantity()!=null?r.getQuantity():0.0;
                        double unit = r.getPrice()!=null?r.getPrice():0.0;
                        qty += q;
                        value += unit * q;
                    }
                }
                Map<String,Object> dayData = new HashMap<>();
                dayData.put("day", days[(7 - i - 1 + 7) % 7]);
                dayData.put("count", qty); // 用于“出库数量”
                dayData.put("value", Math.round(value));
                dailyData.add(dayData);
            }
            
            // 按仓库汇总
            Map<Integer, Map<String,Object>> depStats = new LinkedHashMap<>();
            Map<Integer, String> depNames = depositoryService.findDepositoryAll().stream()
                    .collect(Collectors.toMap(Depository::getId, Depository::getDname));
            for (DepositoryRecord r : records){
                Integer depId = r.getDepositoryId();
                if (depId == null) continue;
                Map<String,Object> m = depStats.computeIfAbsent(depId, k -> {
                    Map<String,Object> x = new HashMap<>();
                    x.put("name", depNames.getOrDefault(k, "仓库"+k));
                    x.put("outboundCount", 0.0);
                    x.put("outboundValue", 0.0);
                    return x;
                });
                double q = r.getQuantity()!=null?r.getQuantity():0.0;
                double unit = r.getPrice()!=null?r.getPrice():0.0;
                m.put("outboundCount", ((Double)m.get("outboundCount")) + q);
                m.put("outboundValue", ((Double)m.get("outboundValue")) + unit * q);
            }
            List<Map<String,Object>> depositoryStats = new ArrayList<>(depStats.values());

            double totalOutboundQtyToday = records.stream()
                    .filter(r -> isToday(r.getCheckTime()))
                    .mapToDouble(r -> r.getQuantity()!=null?r.getQuantity():0.0)
                    .sum();
            double totalValueToday = records.stream()
                    .filter(r -> isToday(r.getCheckTime()))
                    .mapToDouble(r -> (r.getPrice()!=null?r.getPrice():0.0) * (r.getQuantity()!=null?r.getQuantity():0.0))
                    .sum();
            
            result.put("dailyStats", dailyData);
            result.put("depositoryStats", depositoryStats);
            result.put("totalOutboundToday", totalOutboundQtyToday);
            result.put("totalValueToday", Math.round(totalValueToday));
            
            StatusInfo statusInfo = new StatusInfo();
            statusInfo.setMessage("success");
            return new RestResponse(result, 200, statusInfo);
        } catch (Exception e) {
            log.error("=== 出库统计数据API调用异常 ===", e);
            StatusInfo statusInfo = new StatusInfo();
            statusInfo.setMessage("获取出库统计失败：" + e.getMessage());
            return new RestResponse(null, 500, statusInfo);
        }
    }

    /**
     * 获取库存统计数据 - 实时同步（支持筛选）
     */
    @GetMapping("/inventory-stats")
    public RestResponse getInventoryStats(@RequestParam(value = "depositoryId", required = false) Integer depositoryId,
                                          @RequestParam(value = "typeId", required = false) Integer typeId) {
        log.info("=== 库存统计数据API调用开始 === depositoryId={}, typeId={} ", depositoryId, typeId);
        try {
            Map<String, Object> result = new HashMap<>();
            
            // 获取真实材料数据
            List<Material> materials = Optional.ofNullable(materialService.findMaterialAll()).orElse(Collections.emptyList());
            
            // 过滤条件
            if (depositoryId != null) {
                materials = materials.stream()
                        .filter(m -> m != null && Objects.equals(m.getDepositoryId(), depositoryId))
                        .collect(Collectors.toList());
            }
            if (typeId != null) {
                materials = materials.stream()
                        .filter(m -> m != null && Objects.equals(m.getTypeId(), typeId))
                        .collect(Collectors.toList());
            }
            
            // 按类型统计库存（包含未分类）
            Map<Integer, Integer> typeQuantities = new HashMap<>();
            Map<Integer, Double> typeValues = new HashMap<>();
            Map<Integer, String> typeNames = new HashMap<>();
            
            // 类型名称映射（如存在真实类型表，可替换为查询）
            typeNames.put(0, "未分类");
            typeNames.put(1, "电子产品");
            typeNames.put(2, "服装鞋帽");
            typeNames.put(3, "食品饮料");
            typeNames.put(4, "家具家电");
            typeNames.put(5, "日用品");
            typeNames.put(6, "图书文具");
            typeNames.put(7, "体育用品");
            typeNames.put(8, "母婴用品");
            typeNames.put(9, "美妆护肤");
            typeNames.put(10, "汽车用品");
            
            if (materials != null) {
                for (Material material : materials) {
                    if (material != null) {
                        Integer tId = material.getTypeId() != null ? material.getTypeId() : 0; // 0=未分类
                        Integer quantity = material.getQuantity() != null ? material.getQuantity().intValue() : 0;
                        Double value = (material.getPrice() != null && material.getQuantity() != null) 
                                     ? material.getPrice() * material.getQuantity() : 0.0;
                        typeQuantities.put(tId, typeQuantities.getOrDefault(tId, 0) + quantity);
                        typeValues.put(tId, typeValues.getOrDefault(tId, 0.0) + value);
                    }
                }
            }
            
            // 生成图表数据（包含未分类）
            List<Map<String, Object>> categoryStats = new ArrayList<>();
            for (Map.Entry<Integer, String> entry : typeNames.entrySet()) {
                Integer tId = entry.getKey();
                String typeName = entry.getValue();
                
                Map<String, Object> categoryData = new HashMap<>();
                categoryData.put("name", typeName);
                categoryData.put("quantity", typeQuantities.getOrDefault(tId, 0));
                categoryData.put("value", Math.round(typeValues.getOrDefault(tId, 0.0)));
                categoryStats.add(categoryData);
            }
            
            // 计算总体统计
            int totalQuantity = typeQuantities.values().stream().mapToInt(Integer::intValue).sum();
            double totalValue = typeValues.values().stream().mapToDouble(Double::doubleValue).sum();
            
            result.put("categoryStats", categoryStats);
            result.put("totalQuantity", totalQuantity);
            result.put("totalValue", Math.round(totalValue));
            result.put("categoryCount", typeNames.size());
            result.put("materialCount", materials != null ? materials.size() : 0);
            
            log.info("库存统计数据生成完成 - 数量:{} 总价值:{} 条目:{}", totalQuantity, Math.round(totalValue), materials.size());
            log.info("=== 库存统计数据API调用成功结束 ===");
            
            StatusInfo statusInfo = new StatusInfo();
            statusInfo.setMessage("success");
            return new RestResponse(result, 200, statusInfo);
        } catch (Exception e) {
            log.error("=== 库存统计数据API调用异常 ===", e);
            StatusInfo statusInfo = new StatusInfo();
            statusInfo.setMessage("获取库存统计失败：" + e.getMessage());
            return new RestResponse(null, 500, statusInfo);
        }
    }

    private static boolean isToday(Date d){
        if (d == null) return false;
        Calendar c = Calendar.getInstance();
        Date now = c.getTime();
        return startOfDay(d).equals(startOfDay(now));
    }
    private static Date startOfDay(Date d){
        Calendar c = Calendar.getInstance();
        c.setTime(d);
        c.set(Calendar.HOUR_OF_DAY,0);
        c.set(Calendar.MINUTE,0);
        c.set(Calendar.SECOND,0);
        c.set(Calendar.MILLISECOND,0);
        return c.getTime();
    }
    private static Date endOfDay(Date d){
        Calendar c = Calendar.getInstance();
        c.setTime(d);
        c.set(Calendar.HOUR_OF_DAY,23);
        c.set(Calendar.MINUTE,59);
        c.set(Calendar.SECOND,59);
        c.set(Calendar.MILLISECOND,999);
        return c.getTime();
    }
} 