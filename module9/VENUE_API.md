> 场地 API 说明；共享改期、资源配置和设备状态接口见 [共享接口文档](backend/docs/SHARED_API.md)。

# 场地级后端接口契约

所有路径包含现有 /api 前缀，响应沿用Result与PageResult。需要登录。JSON字段采用驼峰。业务错误沿用统一错误响应；时间格式为YYYY-MM-DD与HH:mm，同日且开始早于结束。

## 预约创建

POST /api/reservations

    {"labId":1,"date":"2030-01-01","startTime":"09:00","endTime":"10:00","purpose":"实验","participants":1}

equipmentId可选；为兼容旧页面，只传equipmentId时推导labId，两者均无则拒绝。sourceType省略时按当前用户确定student或teacher。学生不能指定其他来源；external仅管理员录入；teaching要求courseName、courseTeacher、weekNo。来源不是用户角色，不新增external登录身份。

创建返回新增labId、sourceType、课程字段和labName；原equipmentId/name可能为空。sourceType在普通修改中不可变，用户和审批状态也不能由客户端修改。当前普通PUT仅修改pending记录。

GET /api/reservations 额外支持labId、sourceType过滤，原equipmentId、日期和分页参数保留。该接口仍按原有归属权限返回私人记录，不能用它替代全校共享日历。

## 场地可用性

GET /api/labs/{id}/availability?date=2030-01-01&startTime=09:00&endTime=10:00

    {"code":200,"message":"success","data":{"available":false,"reasonCode":"TIME_SLOT_CONFLICT","reason":"时段已被占用"}}

reasonCode取AVAILABLE、LAB_CLOSED、OUTSIDE_OPEN_HOURS、LAB_CLOSURE_CONFLICT或TIME_SLOT_CONFLICT。非法参数和不存在的场地走错误响应。该查询不锁定资源，也不代表用户已经取得预约资格，提交时重新校验。

GET /api/labs/{id}/slots?date=2030-01-01

返回startTime、endTime、available数组，以实验室开放时间为边界，每小时一段，尾段不足一小时保留。旧 /api/equipment/{equipmentId}/slots 路径保留，返回该设备所在实验室整体时段。

GET /api/labs/{id}/calendar?dateFrom=2030-01-01&dateTo=2030-01-07

日期跨度最多31天。数组只含type、startAt、endAt；预约条目另含sourceType。startAt/endAt为日期时间，不包含用户、课程、合同或封闭原因等明细。该日历返回全部来源的占用及active封闭。

## 封闭与恢复

POST /api/labs/{id}/closures

    {"startAt":"2030-01-01T09:00:00","endAt":"2030-01-02T12:00:00","reason":"维修"}

仅管理员或lab.managerId对应的教师负责人允许操作。成功返回封闭记录及id。与活跃预约或其他封闭冲突则拒绝。

POST /api/lab-closures/{id}/cancel

按同样权限取消，仅恢复该条封闭，不修改场地长期管理状态。

## 基础信息维护

实验室原创建/更新请求可追加labType，值为teaching、research、shared，创建省略时shared。更新请求仍需填写原接口要求的完整字段。

管理员 PUT /api/users/{id} 可传grade和bookingPermission，例如 {"grade":3,"bookingPermission":true}。个人profile接口不会接受这些权限字段。grade值为1到4；旧学生迁移后年级为空、许可false，管理员明确授权后才可新预约。

## 暂不提供

已批准预约的改期申请和重审接口、周期课表展开、租借合同支付、运维前端均不在本批。不要用普通PUT绕过审批，也不要给数据库直接写入占用记录来代替服务校验。
