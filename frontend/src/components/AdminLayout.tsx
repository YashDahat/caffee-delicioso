// Admin shell. Site edit: Caffee Delicioso admin links added.
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  Image, Package, CalendarDays, Sparkles, ShoppingCart, Workflow, Plug, Store, Star,
  MessageSquare, LifeBuoy, Users, ScrollText, BadgePercent, BarChart3, Armchair, Coffee,
  UsersRound, Lightbulb, Settings, type LucideIcon,
} from 'lucide-react';
import { useAuth } from '@/context/AuthContext';
import { Button } from '@/components/ui/button';
import { ThemeToggle } from '@/components/theme/ThemeToggle';

const NAV: { to: string; label: string; icon: LucideIcon; testId: string }[] = [
  { to: '/admin/orders', label: 'Orders', icon: ShoppingCart, testId: 'admin-nav-orders' },
  { to: '/admin/seating', label: 'Seating & blackouts', icon: Armchair, testId: 'admin-nav-seating' },
  { to: '/admin/menu-flags', label: 'Menu details', icon: Coffee, testId: 'admin-nav-menu-flags' },
  { to: '/admin/group-requests', label: 'Team requests', icon: UsersRound, testId: 'admin-nav-group-requests' },
  { to: '/admin/suggestions', label: 'Suggestions', icon: Lightbulb, testId: 'admin-nav-suggestions' },
  { to: '/admin/site-settings', label: 'Site settings', icon: Settings, testId: 'admin-nav-site-settings' },
  { to: '/admin/media', label: 'Media library', icon: Image, testId: 'admin-nav-media' },
  { to: '/admin/products', label: 'Products', icon: Package, testId: 'admin-nav-products' },
  { to: '/admin/events', label: 'Events', icon: CalendarDays, testId: 'admin-nav-events' },
  { to: '/admin/recommendations', label: 'Recommendations', icon: Sparkles, testId: 'admin-nav-recommendations' },
  { to: '/admin/workflow', label: 'Workflow', icon: Workflow, testId: 'admin-nav-workflow' },
  { to: '/admin/connectors', label: 'Connectors', icon: Plug, testId: 'admin-nav-connectors' },
  { to: '/admin/branches', label: 'Branches', icon: Store, testId: 'admin-nav-branches' },
  { to: '/admin/reviews', label: 'Reviews', icon: Star, testId: 'admin-nav-reviews' },
  { to: '/admin/loyalty', label: 'Loyalty & Discounts', icon: BadgePercent, testId: 'admin-nav-loyalty' },
  { to: '/admin/feedback', label: 'Feedback', icon: MessageSquare, testId: 'admin-nav-feedback' },
  { to: '/admin/support', label: 'Support', icon: LifeBuoy, testId: 'admin-nav-support' },
  { to: '/admin/users', label: 'Users', icon: Users, testId: 'admin-nav-users' },
  { to: '/admin/analytics', label: 'Analytics', icon: BarChart3, testId: 'admin-nav-analytics' },
  { to: '/admin/logs', label: 'Logs', icon: ScrollText, testId: 'admin-nav-logs' },
];

export default function AdminLayout() {
  const { logout, user } = useAuth();
  const navigate = useNavigate();

  const isStaff = user?.role === 'STAFF';
  const nav = isStaff ? NAV.filter((n) => n.to === '/admin/orders') : NAV;

  const onLogout = () => {
    logout();
    navigate('/');
  };

  const linkClass = ({ isActive }: { isActive: boolean }) =>
    `flex items-center gap-2 rounded-md px-3 py-2 text-sm font-medium ${isActive ? 'bg-primary text-primary-foreground' : 'hover:bg-muted'}`;

  return (
    <div className="flex h-screen flex-col overflow-hidden bg-background text-foreground">
      <header className="flex shrink-0 items-center justify-between border-b px-4 py-3">
        <Link to="/admin/orders" className="font-display text-lg">Admin</Link>
        <div className="flex items-center gap-3">
          <Link to="/" className="text-sm text-muted-foreground hover:underline">View site</Link>
          <ThemeToggle />
          <Button variant="outline" size="sm" onClick={onLogout} data-testid="admin-logout">Log out</Button>
        </div>
      </header>
      <div className="site-container flex min-h-0 flex-1 gap-6 py-6">
        <aside className="w-48 shrink-0 space-y-1 overflow-y-auto">
          {nav.map(({ to, label, icon: Icon, testId }) => (
            <NavLink key={to} to={to} className={linkClass} data-testid={testId}>
              <Icon className="h-4 w-4 shrink-0" />
              <span>{label}</span>
            </NavLink>
          ))}
        </aside>
        <main className="min-w-0 flex-1 overflow-y-auto">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
