$p = Invoke-RestMethod -Uri 'http://localhost:8080/vortex/api/admin/products' -Method GET
Write-Host "Products count: $($p.data.Count)"
Write-Host "First prod: $($p.data[0].title) | Price: $($p.data[0].price) | SKU: $($p.data[0].sku)"

$s = Invoke-RestMethod -Uri 'http://localhost:8080/vortex/api/admin/stocks' -Method GET
Write-Host "Stocks count: $($s.data.Count)"
Write-Host "First stock: $($s.data[0].productName) ($($s.data[0].color) / $($s.data[0].size)) Qty: $($s.data[0].stocks_remaining)"

$a = Invoke-RestMethod -Uri 'http://localhost:8080/vortex/api/admin/analytics' -Method GET
Write-Host "Analytics: Total Revenue = $($a.data.totalRevenue) | Total Orders = $($a.data.totalOrders) | Active Stock = $($a.data.activeStockUnits) | Critical Count = $($a.data.criticalLowStockCount)"
Write-Host "First Order: $($a.data.orders[0].orderId) | Total: $($a.data.orders[0].total) | Status: $($a.data.orders[0].status)"
