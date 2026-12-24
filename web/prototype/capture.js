const { chromium } = require('playwright');
const path = require('path');
const fs = require('fs');

async function captureCards() {
  const outputDir = path.join(__dirname, '../../docs/design');
  if (!fs.existsSync(outputDir)) {
    fs.mkdirSync(outputDir, { recursive: true });
  }

  const browser = await chromium.launch();
  const context = await browser.newContext({
    viewport: { width: 390, height: 844 },
    deviceScaleFactor: 2 // Retina
  });
  const page = await context.newPage();

  // HTML 파일 로드
  const htmlPath = `file://${path.join(__dirname, 'index.html')}`;
  await page.goto(htmlPath);
  await page.waitForTimeout(500); // 초기 로드 대기

  // 카드 8장 캡처 (모든 카드가 표시되는 기본 상태)
  const totalCards = 8;

  for (let i = 0; i < totalCards; i++) {
    // 카드 전환 및 애니메이션 대기
    await page.waitForTimeout(300);

    // 현재 활성 카드 번호 확인
    const cardNum = await page.evaluate(() => {
      const activeCard = document.querySelector('.card.active');
      return activeCard ? activeCard.dataset.card : null;
    });

    if (cardNum) {
      const filename = `card-${cardNum}.png`;
      await page.screenshot({
        path: path.join(outputDir, filename),
        clip: { x: 0, y: 0, width: 390, height: 844 }
      });
      console.log(`Captured: ${filename}`);
    }

    // 다음 카드로 이동 (마지막 아니면)
    if (i < totalCards - 1) {
      await page.click('.tap-area.right');
      await page.waitForTimeout(400); // 전환 애니메이션 대기
    }
  }

  await browser.close();
  console.log('All cards captured successfully!');
}

captureCards().catch(console.error);
