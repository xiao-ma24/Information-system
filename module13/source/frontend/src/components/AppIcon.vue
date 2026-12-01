<script setup>
import {
  ArrowLeft,
  ArrowRight,
  Award,
  BookOpen,
  Check,
  ChevronRight,
  CircleHelp,
  ClipboardList,
  FileText,
  FlaskConical,
  Microscope,
  GraduationCap,
  Home,
  UserRound,
  UsersRound,
  LibraryBig,
  CreditCard,
  Mail,
  LayoutGrid,
  ExternalLink,
  Menu,
  RefreshCw,
  School,
  Search,
  ShieldCheck,
  X,
} from "lucide-vue-next";
defineProps({
  name: { type: String, required: true },
  size: { type: Number, default: 20 },
});
const icons = {
  home: Home,
  user: UserRound,
  users: UsersRound,
  library: LibraryBig,
  lab: FlaskConical,
  research: Microscope,
  card: CreditCard,
  mail: Mail,
  grid: LayoutGrid,
  external: ExternalLink,
  book: BookOpen,
  graduation: GraduationCap,
  award: Award,
  school: School,
  arrow: ArrowRight,
  back: ArrowLeft,
  chevron: ChevronRight,
  help: CircleHelp,
  file: FileText,
  list: ClipboardList,
  search: Search,
  refresh: RefreshCw,
  check: Check,
  shield: ShieldCheck,
  menu: Menu,
  close: X,
};
</script>

<template>
  <component
    :is="icons[name] || FileText"
    :size="size"
    :stroke-width="1.7"
    aria-hidden="true"
  />
</template>
