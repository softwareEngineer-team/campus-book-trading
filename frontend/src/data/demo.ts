// 仅用于界面参考，不写入数据库。接入真实接口时替换数据来源。
export type ListingStatus = 'ON_SALE' | 'RESERVED' | 'SOLD' | 'WITHDRAWN'
export type BookCondition = 'NEAR_NEW' | 'LIGHTLY_USED' | 'HEAVILY_USED' | 'DAMAGED'

export interface DemoBook {
  id: number
  title: string
  subtitle: string
  author: string
  publisher: string
  edition: string | null
  course: string | null
  price: string
  condition: BookCondition
  status: ListingStatus
  seller: string
  color: string
  accent: string
  coverLabel: string
  description: string
}

export const listingStatusTones = {
  ON_SALE: 'green',
  RESERVED: 'amber',
  SOLD: 'blue',
  WITHDRAWN: 'neutral',
} as const

export const statusLabels: Record<ListingStatus, string> = {
  ON_SALE: '在售',
  RESERVED: '已预约',
  SOLD: '已售出',
  WITHDRAWN: '已下架',
}

export const conditionLabels: Record<BookCondition, string> = {
  NEAR_NEW: '几乎全新',
  LIGHTLY_USED: '轻微使用',
  HEAVILY_USED: '明显使用',
  DAMAGED: '存在破损',
}

export const demoBooks: DemoBook[] = [
  {
    id: 1,
    title: '高等数学（上册）',
    subtitle: 'ADVANCED MATHEMATICS',
    author: '同济大学数学系',
    publisher: '高等教育出版社',
    edition: '第七版',
    course: '高等数学',
    price: '18.00',
    condition: 'LIGHTLY_USED',
    status: 'ON_SALE',
    seller: '林同学',
    color: '#e4ece5',
    accent: '#355b4e',
    coverLabel: 'MATHEMATICS / 01',
    description: '封面完整，内页有少量铅笔笔记，重点章节做了标记。希望它能陪你度过下一个学期。',
  },
  {
    id: 2,
    title: '大学英语综合教程 2',
    subtitle: 'COLLEGE ENGLISH',
    author: '李荫华',
    publisher: '上海外语教育出版社',
    edition: '第二版',
    course: '大学英语',
    price: '12.00',
    condition: 'NEAR_NEW',
    status: 'ON_SALE',
    seller: '小周',
    color: '#e8e2d3',
    accent: '#8b6844',
    coverLabel: 'LANGUAGE / 02',
    description: '内页干净，无缺页，无明显折角。版本信息请与自己的课程要求核对。',
  },
  {
    id: 3,
    title: 'Python 程序设计',
    subtitle: 'THINK IN PYTHON',
    author: '示例作者',
    publisher: '人民邮电出版社',
    edition: '第二版',
    course: '程序设计',
    price: '25.00',
    condition: 'LIGHTLY_USED',
    status: 'RESERVED',
    seller: '陈同学',
    color: '#e2e7ee',
    accent: '#49647f',
    coverLabel: 'COMPUTER SCIENCE / 03',
    description: '有少量学习笔记，例题清晰。本书为界面展示用示例教材。',
  },
  {
    id: 4,
    title: '线性代数',
    subtitle: 'LINEAR ALGEBRA',
    author: '同济大学数学系',
    publisher: '高等教育出版社',
    edition: null,
    course: '线性代数',
    price: '10.00',
    condition: 'HEAVILY_USED',
    status: 'ON_SALE',
    seller: '阿禾',
    color: '#ecdfd9',
    accent: '#915e50',
    coverLabel: 'MATHEMATICS / 04',
    description: '书中有较多笔记，使用痕迹明显，但没有缺页。版本暂未填写，请预约前确认。',
  },
  {
    id: 5,
    title: '管理学',
    subtitle: 'PRINCIPLES OF MANAGEMENT',
    author: '示例作者',
    publisher: '高等教育出版社',
    edition: '第五版',
    course: '管理学',
    price: '20.00',
    condition: 'NEAR_NEW',
    status: 'ON_SALE',
    seller: '许同学',
    color: '#e6e3ee',
    accent: '#706088',
    coverLabel: 'MANAGEMENT / 05',
    description: '仅使用一个学期，整体保存良好，可通过预约沟通交接。',
  },
  {
    id: 6,
    title: '概率论与数理统计',
    subtitle: 'PROBABILITY & STATISTICS',
    author: '浙江大学',
    publisher: '高等教育出版社',
    edition: '第四版',
    course: null,
    price: '16.00',
    condition: 'LIGHTLY_USED',
    status: 'ON_SALE',
    seller: '林同学',
    color: '#e4e8d6',
    accent: '#677347',
    coverLabel: 'MATHEMATICS / 06',
    description: '少量划线，习题部分保留完整。课程信息尚未填写。',
  },
  {
    id: 7,
    title: '数据结构',
    subtitle: 'DATA STRUCTURES',
    author: '严蔚敏、吴伟民',
    publisher: '清华大学出版社',
    edition: 'C语言版',
    course: '数据结构',
    price: '22.00',
    condition: 'LIGHTLY_USED',
    status: 'RESERVED',
    seller: '方同学',
    color: '#dfe9e8',
    accent: '#3b716c',
    coverLabel: 'COMPUTER SCIENCE / 07',
    description: '有少量代码批注，书脊完整。本教材已预约，当前不接受新预约。',
  },
  {
    id: 8,
    title: '大学物理（上册）',
    subtitle: 'UNIVERSITY PHYSICS',
    author: '示例作者',
    publisher: '高等教育出版社',
    edition: '第三版',
    course: '大学物理',
    price: '0.00',
    condition: 'HEAVILY_USED',
    status: 'ON_SALE',
    seller: '毕业生小赵',
    color: '#e9e1cb',
    accent: '#8c743a',
    coverLabel: 'NATURAL SCIENCE / 08',
    description: '毕业赠送，有笔记和使用痕迹，无缺页。免费教材同样需要通过正常预约流程交接。',
  },
]
