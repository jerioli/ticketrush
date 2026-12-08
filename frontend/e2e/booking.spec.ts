import { expect, test } from '@playwright/test';

test.skip(!process.env.E2E_BASE_URL, 'Set E2E_BASE_URL after starting the full stack.');

test('customer joins the waiting room and reserves a demo seat', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'TicketRush Demo Night' })).toBeVisible();
  await page.getByRole('link', { name: /TicketRush Demo Night/ }).click();

  await page.getByRole('link', { name: 'Log in' }).click();
  await page.getByLabel('Email').fill('customer@ticketrush.local');
  await page.getByLabel('Password').fill('DemoPass123!');
  await page.getByRole('button', { name: 'Log in' }).click();
  await expect(page).toHaveURL('/');

  await page.getByRole('link', { name: /TicketRush Demo Night/ }).click();
  await page.getByRole('button', { name: 'Join waiting room' }).click();
  await expect(page.getByText('You are admitted.')).toBeVisible();

  await page.locator('.seat.available').first().click();
  await page.getByRole('button', { name: 'Reserve selected seats' }).click();
  await expect(page).toHaveURL(/\/reservations\//);
  await expect(page.getByRole('heading', { name: 'Your seats are held.' })).toBeVisible();

  await page.getByRole('button', { name: 'Release seats' }).click();
  await expect(page.getByRole('heading', { name: 'Reservation cancelled.' })).toBeVisible();
});
