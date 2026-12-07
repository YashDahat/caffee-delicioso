import { BrowserRouter, Routes, Route, Outlet, Navigate } from 'react-router-dom'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { AuthProvider } from '@/context/AuthContext'
import { CartProvider } from '@/cart/CartContext'
import { BranchProvider } from '@/context/BranchContext'
import { ThemeProvider } from '@/components/theme/ThemeProvider'
import { Toaster } from '@/components/ui/sonner'
import { SiteLayout } from '@/shell'
import siteConfig from '@/config/siteConfig'
import HomePage from '@/pages/HomePage'
import LoginPage from '@/pages/LoginPage'
import SignupPage from '@/pages/SignupPage'
import CartPage from '@/pages/CartPage'
import CheckoutPage from '@/pages/CheckoutPage'
import GalleryPage from '@/pages/GalleryPage'
import ProductsPage from '@/pages/ProductsPage'
import ProductDetailPage from '@/pages/ProductDetailPage'
import EventsPage from '@/pages/EventsPage'
import EventDetailPage from '@/pages/EventDetailPage'
import OrdersPage from '@/pages/OrdersPage'
import OrderDetailPage from '@/pages/OrderDetailPage'
import BranchesPage from '@/pages/BranchesPage'
import SupportPage from '@/pages/SupportPage'
import AccountPage from '@/pages/AccountPage'
import LoyaltyTermsPage from '@/pages/LoyaltyTermsPage'
import ForgotPasswordPage from '@/pages/ForgotPasswordPage'
import ResetPasswordPage from '@/pages/ResetPasswordPage'
import MenuPage from '@/pages/MenuPage'
import BookPage from '@/pages/BookPage'
import GroupsPage from '@/pages/GroupsPage'
import TrackPage from '@/pages/TrackPage'
import WorkPage from '@/pages/WorkPage'
import VisitPage from '@/pages/VisitPage'
import StoryPage from '@/pages/StoryPage'
import RewardsPage from '@/pages/RewardsPage'
import SuggestPage from '@/pages/SuggestPage'
import SeoPage from '@/pages/SeoPage'
import AdminSeatingPage from '@/pages/admin/AdminSeatingPage'
import AdminMenuFlagsPage from '@/pages/admin/AdminMenuFlagsPage'
import AdminGroupRequestsPage from '@/pages/admin/AdminGroupRequestsPage'
import AdminSuggestionsPage from '@/pages/admin/AdminSuggestionsPage'
import AdminSiteSettingsPage from '@/pages/admin/AdminSiteSettingsPage'
import AdminMediaPage from '@/pages/admin/AdminMediaPage'
import AdminSupportPage from '@/pages/admin/AdminSupportPage'
import AdminUsersPage from '@/pages/admin/AdminUsersPage'
import AdminProductsPage from '@/pages/admin/AdminProductsPage'
import AdminEventsPage from '@/pages/admin/AdminEventsPage'
import AdminRecommendationsPage from '@/pages/admin/AdminRecommendationsPage'
import OrderBoardPage from '@/pages/admin/OrderBoardPage'
import AdminOrdersArchivePage from '@/pages/admin/AdminOrdersArchivePage'
import AdminWorkflowPage from '@/pages/admin/AdminWorkflowPage'
import AdminConnectorsPage from '@/pages/admin/AdminConnectorsPage'
import AdminBranchesPage from '@/pages/admin/AdminBranchesPage'
import AdminReviewsPage from '@/pages/admin/AdminReviewsPage'
import AdminFeedbackPage from '@/pages/admin/AdminFeedbackPage'
import AdminAnalyticsPage from '@/pages/admin/AdminAnalyticsPage'
import AdminLogsPage from '@/pages/admin/AdminLogsPage'
import LoyaltyAdminLayout from '@/components/admin/LoyaltyAdminLayout'
import LoyaltyOverviewPage from '@/pages/admin/loyalty/OverviewPage'
import LoyaltyCustomersPage from '@/pages/admin/loyalty/CustomersPage'
import LoyaltyCodesPage from '@/pages/admin/loyalty/CodesPage'
import LoyaltyTriggersPage from '@/pages/admin/loyalty/TriggersPage'
import LoyaltyTiersPage from '@/pages/admin/loyalty/TiersPage'
import LoyaltyScoringPage from '@/pages/admin/loyalty/ScoringPage'
import LoyaltySettingsPage from '@/pages/admin/loyalty/SettingsPage'
import RequireAuth from '@/components/RequireAuth'
import RequireAdmin from '@/components/RequireAdmin'
import RequireBoardAccess from '@/components/RequireBoardAccess'
import AdminLayout from '@/components/AdminLayout'

const queryClient = new QueryClient()

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <ThemeProvider>
      <AuthProvider>
        <BranchProvider>
        <CartProvider>
          <Toaster richColors position="bottom-left" />
          <BrowserRouter>
            <Routes>
              <Route
                element={
                  <SiteLayout config={siteConfig}>
                    <Outlet />
                  </SiteLayout>
                }
              >
                <Route path="/" element={<HomePage />} />
                <Route path="/menu" element={<MenuPage />} />
                <Route path="/book" element={<BookPage />} />
                <Route path="/work" element={<WorkPage />} />
                <Route path="/groups" element={<GroupsPage />} />
                <Route path="/visit" element={<VisitPage />} />
                <Route path="/story" element={<StoryPage />} />
                <Route path="/rewards" element={<RewardsPage />} />
                <Route path="/suggest" element={<SuggestPage />} />
                <Route path="/track/:id" element={<RequireAuth><TrackPage /></RequireAuth>} />
                <Route path="/late-night-cafe-baner" element={<SeoPage />} />
                <Route path="/work-friendly-cafe-pancard-club-road" element={<SeoPage />} />
                <Route path="/cafe-near-balewadi" element={<SeoPage />} />
                <Route path="/cafe-near-aundh" element={<SeoPage />} />
                <Route path="/cafe-near-pimple-nilakh" element={<SeoPage />} />
                <Route path="/login" element={<LoginPage />} />
                <Route path="/signup" element={<SignupPage />} />
                <Route path="/forgot-password" element={<ForgotPasswordPage />} />
                <Route path="/reset-password" element={<ResetPasswordPage />} />
                <Route path="/cart" element={<CartPage />} />
                <Route path="/products" element={<ProductsPage />} />
                <Route path="/products/:slug" element={<ProductDetailPage />} />
                <Route path="/events" element={<EventsPage />} />
                <Route path="/events/:slug" element={<EventDetailPage />} />
                <Route path="/branches" element={<BranchesPage />} />
                <Route path="/gallery" element={<GalleryPage />} />
                <Route path="/loyalty-terms" element={<LoyaltyTermsPage />} />
                <Route path="/support" element={<RequireAuth><SupportPage /></RequireAuth>} />
                <Route path="/orders" element={<RequireAuth><OrdersPage /></RequireAuth>} />
                <Route path="/orders/:id" element={<RequireAuth><OrderDetailPage /></RequireAuth>} />
                <Route path="/account" element={<RequireAuth><AccountPage /></RequireAuth>} />
                <Route path="/checkout" element={<RequireAuth><CheckoutPage /></RequireAuth>} />
                <Route path="*" element={<HomePage />} />
              </Route>

              <Route
                path="/admin"
                element={<RequireBoardAccess><AdminLayout /></RequireBoardAccess>}
              >
                <Route index element={<Navigate to="orders" replace />} />
                <Route path="orders" element={<OrderBoardPage />} />
                <Route path="order-archive" element={<RequireAdmin><AdminOrdersArchivePage /></RequireAdmin>} />
                <Route path="seating" element={<RequireAdmin><AdminSeatingPage /></RequireAdmin>} />
                <Route path="menu-flags" element={<RequireAdmin><AdminMenuFlagsPage /></RequireAdmin>} />
                <Route path="group-requests" element={<RequireAdmin><AdminGroupRequestsPage /></RequireAdmin>} />
                <Route path="suggestions" element={<RequireAdmin><AdminSuggestionsPage /></RequireAdmin>} />
                <Route path="site-settings" element={<RequireAdmin><AdminSiteSettingsPage /></RequireAdmin>} />
                <Route path="media" element={<RequireAdmin><AdminMediaPage /></RequireAdmin>} />
                <Route path="support" element={<RequireAdmin><AdminSupportPage /></RequireAdmin>} />
                <Route path="users" element={<RequireAdmin><AdminUsersPage /></RequireAdmin>} />
                <Route path="products" element={<RequireAdmin><AdminProductsPage /></RequireAdmin>} />
                <Route path="events" element={<RequireAdmin><AdminEventsPage /></RequireAdmin>} />
                <Route path="recommendations" element={<RequireAdmin><AdminRecommendationsPage /></RequireAdmin>} />
                <Route path="workflow" element={<RequireAdmin><AdminWorkflowPage /></RequireAdmin>} />
                <Route path="connectors" element={<RequireAdmin><AdminConnectorsPage /></RequireAdmin>} />
                <Route path="branches" element={<RequireAdmin><AdminBranchesPage /></RequireAdmin>} />
                <Route path="reviews" element={<RequireAdmin><AdminReviewsPage /></RequireAdmin>} />
                <Route path="feedback" element={<RequireAdmin><AdminFeedbackPage /></RequireAdmin>} />
                <Route path="loyalty" element={<RequireAdmin><LoyaltyAdminLayout /></RequireAdmin>}>
                  <Route index element={<LoyaltyOverviewPage />} />
                  <Route path="customers" element={<LoyaltyCustomersPage />} />
                  <Route path="codes" element={<LoyaltyCodesPage />} />
                  <Route path="triggers" element={<LoyaltyTriggersPage />} />
                  <Route path="tiers" element={<LoyaltyTiersPage />} />
                  <Route path="scoring" element={<LoyaltyScoringPage />} />
                  <Route path="settings" element={<LoyaltySettingsPage />} />
                </Route>
                <Route path="analytics" element={<RequireAdmin><AdminAnalyticsPage /></RequireAdmin>} />
                <Route path="logs" element={<RequireAdmin><AdminLogsPage /></RequireAdmin>} />
              </Route>
            </Routes>
          </BrowserRouter>
        </CartProvider>
        </BranchProvider>
      </AuthProvider>
      </ThemeProvider>
    </QueryClientProvider>
  )
}
