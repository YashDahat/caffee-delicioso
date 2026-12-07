// Caffee Delicioso — site configuration.
import type { SiteConfig } from '@/shell';

export const siteConfig: SiteConfig = {
  header: {
    brandName: 'Caffee Delicioso',
    logoUrl: null,
    navLinks: [
      { label: 'Menu', href: '/menu' },
      { label: 'Book', href: '/book' },
      { label: 'Work late', href: '/work' },
      { label: 'Groups', href: '/groups' },
      { label: 'Visit', href: '/visit' },
      { label: 'Support', href: '/support' },
    ],
    ctaButton: { label: 'Hold a table', href: '/book' },
    showAuth: true,
    showCart: false,
    bgClass: 'bg-background/95 backdrop-blur',
    textClass: 'text-foreground',
    hoverClass: 'hover:text-primary',
    ctaClass: 'bg-primary text-primary-foreground hover:bg-primary/90',
  },
  footer: {
    brandName: 'Caffee Delicioso',
    tagline: 'Open daily till 2 AM. A Boho corner of Pancard Club Road for long coffees, Korean buns and work that runs late. Write to us via Support: we reply within a day, usually much sooner.',
    address: 'Pride Valencia, Pancard Club Road, Baner Gaon, Baner, Pune 411069',
    phone: '+91 75076 57070',
    email: null,
    openingHours: 'Mon to Sat 8 AM to 2 AM, Sun 8:30 AM to 2 AM (WhatsApp +91 75076 57070)',
    quickLinks: [
      { label: 'Menu & order ahead', href: '/menu' },
      { label: 'Book a table', href: '/book' },
      { label: 'Team orders', href: '/groups' },
      { label: 'Our story', href: '/story' },
      { label: 'Rewards', href: '/rewards' },
      { label: 'Suggest an idea', href: '/suggest' },
      { label: 'My account', href: '/account' },
      { label: 'Support', href: '/support' },
      { label: 'Loyalty terms', href: '/loyalty-terms' },
      { label: 'WhatsApp us', href: 'https://wa.me/917507657070', external: true },
      { label: 'Late-night cafe, Baner', href: '/late-night-cafe-baner' },
      { label: 'Work-friendly cafe, Pancard Club Road', href: '/work-friendly-cafe-pancard-club-road' },
      { label: 'Cafe near Balewadi', href: '/cafe-near-balewadi' },
      { label: 'Cafe near Aundh', href: '/cafe-near-aundh' },
      { label: 'Cafe near Pimple Nilakh', href: '/cafe-near-pimple-nilakh' },
    ],
    socialLinks: [{ platform: 'whatsapp', url: 'https://wa.me/917507657070' }],
    bgClass: 'bg-card',
    textClass: 'text-muted-foreground',
    accentClass: 'hover:text-primary',
  },
};

export default siteConfig;
