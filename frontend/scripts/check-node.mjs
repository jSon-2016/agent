const major = Number(process.versions.node.split('.')[0]);

if (major < 18) {
  console.error(`
[agent-workorder-web] 需要 Node.js >= 18，当前为 ${process.versions.node}

请升级 Node 后重试，例如（已安装 nvm-windows）：
  nvm install 20
  nvm use 20
  node -v
  cd frontend
  npm install
  npm run dev
`);
  process.exit(1);
}
