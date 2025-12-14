import { Layout, Menu } from 'antd';
import {
  AppstoreOutlined,
  LineChartOutlined,
  ThunderboltOutlined,
  FileTextOutlined,
} from '@ant-design/icons';
import { BrowserRouter as Router, Routes, Route, Link, useLocation } from 'react-router-dom';
import './App.css';
import PortfolioPage from './pages/Portfolio';
import NewsPage from './pages/News';
import ReportsPage from './pages/Reports';
import DashboardPage from './pages/Dashboard';

const { Sider, Content } = Layout;

const menuItems = [
  { key: '/', icon: <AppstoreOutlined />, label: '仪表盘', path: '/' },
  { key: '/portfolio', icon: <LineChartOutlined />, label: '持仓统计', path: '/portfolio' },
  { key: '/news', icon: <ThunderboltOutlined />, label: '市场资讯', path: '/news' },
  { key: '/reports', icon: <FileTextOutlined />, label: 'AI分析', path: '/reports' },
];

const AppContent = () => {
  const location = useLocation();

  return (
    <Layout className="app-layout">
      <Sider className="sidebar" width={200} collapsedWidth={60} collapsible breakpoint="lg">
        <div className="logo-container">
          <div className="logo-icon"><span>C</span></div>
          <div className="logo-text">加密投资助手</div>
        </div>
        <Menu
          className="nav-menu"
          mode="inline"
          selectedKeys={[location.pathname]}
          items={menuItems.map(item => ({
            key: item.key,
            icon: item.icon,
            label: <Link to={item.path}>{item.label}</Link>,
          }))}
        />
      </Sider>
      <Layout>
        <Content className="app-content">
          <Routes>
            <Route path="/" element={<DashboardPage />} />
            <Route path="/portfolio" element={<PortfolioPage />} />
            <Route path="/news" element={<NewsPage />} />
            <Route path="/reports" element={<ReportsPage />} />
          </Routes>
        </Content>
      </Layout>
    </Layout>
  );
};

function App() {
  return (
    <Router>
      <AppContent />
    </Router>
  );
}

export default App;
