import { getErrorMessage } from '../error-codes'

describe('getErrorMessage', () => {
  describe('HTTP standard error codes', () => {
    it('returns message for 400', () => {
      expect(getErrorMessage(400)).toBe('请求参数错误')
    })

    it('returns message for 401', () => {
      expect(getErrorMessage(401)).toBe('未授权，请重新登录')
    })

    it('returns message for 403', () => {
      expect(getErrorMessage(403)).toBe('拒绝访问')
    })

    it('returns message for 404', () => {
      expect(getErrorMessage(404)).toBe('请求的资源不存在')
    })

    it('returns message for 500', () => {
      expect(getErrorMessage(500)).toBe('服务器内部错误')
    })

    it('returns message for 429', () => {
      expect(getErrorMessage(429)).toBe('请求过于频繁，请稍后再试')
    })
  })

  describe('business error codes - user module', () => {
    it('returns message for 1001 (wrong credentials)', () => {
      expect(getErrorMessage(1001)).toBe('用户名或密码错误')
    })

    it('returns message for 1002 (account disabled)', () => {
      expect(getErrorMessage(1002)).toBe('账号已被禁用')
    })

    it('returns message for 1003 (captcha error)', () => {
      expect(getErrorMessage(1003)).toBe('验证码错误')
    })

    it('returns message for 1004 (username exists)', () => {
      expect(getErrorMessage(1004)).toBe('用户名已存在')
    })

    it('returns message for 1005 (pending review)', () => {
      expect(getErrorMessage(1005)).toBe('账号待管理员审核')
    })

    it('returns message for 1006 (review status invalid)', () => {
      expect(getErrorMessage(1006)).toBe('仅待审核用户可执行审核操作')
    })
  })

  describe('business error codes - equipment module', () => {
    it('returns message for 2001', () => {
      expect(getErrorMessage(2001)).toBe('设备不存在')
    })

    it('returns message for 2002', () => {
      expect(getErrorMessage(2002)).toBe('设备当前不可用')
    })

    it('returns message for 2003', () => {
      expect(getErrorMessage(2003)).toBe('设备已被预约')
    })

    it('returns message for 2004 & 2005', () => {
      expect(getErrorMessage(2004)).toBe('设备不属于指定实验室')
      expect(getErrorMessage(2005)).toBe('设备状态变更不允许')
    })
  })

  describe('business error codes - reservation module', () => {
    it('returns message for 3001 (time conflict)', () => {
      expect(getErrorMessage(3001)).toBe('预约时段冲突')
    })

    it('returns message for 3002 (max reservations)', () => {
      expect(getErrorMessage(3002)).toBe('超过最大预约数量限制')
    })

    it('returns message for 3003 (insufficient credit)', () => {
      expect(getErrorMessage(3003)).toBe('信用积分不足')
    })

    it('returns message for 3004 (cancel timeout)', () => {
      expect(getErrorMessage(3004)).toBe('已超过取消时间限制')
    })

    it('returns message for 3005 (already processed)', () => {
      expect(getErrorMessage(3005)).toBe('预约不存在或已被处理')
    })

    it('returns message for extended reservation codes (3012, 3017, 3018)', () => {
      expect(getErrorMessage(3012)).toBe('仅大三和大四学生可预约')
      expect(getErrorMessage(3017)).toBe('学生预约必须填写指导教师')
      expect(getErrorMessage(3018)).toBe('使用人数超过实验室容量')
    })
  })

  describe('business error codes - lab, teaching, rental, maintenance modules', () => {
    it('returns message for 4001 & 4002', () => {
      expect(getErrorMessage(4001)).toBe('实验室不存在')
      expect(getErrorMessage(4002)).toBe('实验室已关闭')
    })

    it('returns message for teaching, rental, and maintenance error codes', () => {
      expect(getErrorMessage(6001)).toBe('教学课程不存在')
      expect(getErrorMessage(7001)).toBe('校外租借记录不存在')
      expect(getErrorMessage(8001)).toBe('运维单据不存在')
      expect(getErrorMessage(8003)).toBe('耗材库存不足')
    })
  })

  describe('unknown error codes', () => {
    it('returns default message for unknown code', () => {
      expect(getErrorMessage(9999)).toBe('未知错误')
    })

    it('returns default message for 0', () => {
      expect(getErrorMessage(0)).toBe('未知错误')
    })
  })
})
