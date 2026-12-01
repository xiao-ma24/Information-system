import { ROLE_STUDENT, ROLE_TEACHER } from './roles'

export const RULE_TARGET_ROLE_ALL = 'all' as const
export type RuleTargetRole = typeof RULE_TARGET_ROLE_ALL | typeof ROLE_TEACHER | typeof ROLE_STUDENT

export const RULE_TARGET_ROLE_OPTIONS = [
  { label: '所有人', value: RULE_TARGET_ROLE_ALL },
  { label: '教师', value: ROLE_TEACHER },
  { label: '学生', value: ROLE_STUDENT },
] as const

export const RULE_TARGET_ROLE_LABELS: Record<RuleTargetRole, string> = {
  [RULE_TARGET_ROLE_ALL]: '所有人',
  [ROLE_TEACHER]: '教师',
  [ROLE_STUDENT]: '学生',
}

export function createDefaultRuleCreateParams() {
  return {
    name: '',
    targetRole: RULE_TARGET_ROLE_ALL,
    maxDuration: 4,
    maxAdvanceDays: 7,
    minCancelHours: 24,
    maxActiveReservations: 3,
    priority: 0,
    minCreditScore: 60,
  }
}
