import DashboardOverview from 'components/dashboard/DashboardOverview';

const actions = [
  {
    "href": "/admin/apartment",
    "title": "Căn hộ và hộ gia đình",
    "description": "Tra cứu căn hộ, thành viên và yêu cầu đổi chủ hộ."
  },
  {
    "href": "/admin/resident",
    "title": "Cư dân",
    "description": "Tìm hồ sơ và quản lý thông tin cư dân."
  },
  {
    "href": "/admin/bill",
    "title": "Hóa đơn và khoản thu",
    "description": "Lập hóa đơn, quản lý đợt thu và xem thống kê."
  }
];

export default function HomePage() {
  return <DashboardOverview actions={actions} />;
}
