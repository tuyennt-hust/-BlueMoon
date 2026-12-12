import DashboardOverview from 'components/dashboard/DashboardOverview';

const actions = [
  {
    "href": "/user/payment",
    "title": "Thanh toán",
    "description": "Xem hóa đơn được cấp quyền và lịch sử giao dịch."
  },
  {
    "href": "/user/profile-user",
    "title": "Hồ sơ cư dân",
    "description": "Xem thông tin cá nhân, căn hộ và thành viên trong hộ."
  }
];

export default function HomePage() {
  return <DashboardOverview actions={actions} />;
}
