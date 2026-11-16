$stockUpdate = @{ stockId = 101; newQty = 15 } | ConvertTo-Json
$resStock = Invoke-RestMethod -Uri 'http://localhost:8080/vortex/api/admin/stocks' -Method POST -Body $stockUpdate -ContentType 'application/json'
Write-Host "Stock update response: $($resStock.message) | Success: $($resStock.status)"

$orderUpdate = @{ orderId = 'VTX-2026-89412'; newStatus = 'SHIPPED' } | ConvertTo-Json
$resOrder = Invoke-RestMethod -Uri 'http://localhost:8080/vortex/api/admin/orders' -Method POST -Body $orderUpdate -ContentType 'application/json'
Write-Host "Order update response: $($resOrder.message) | Status: $($resOrder.data)"

$delRes = Invoke-RestMethod -Uri 'http://localhost:8080/vortex/api/admin/products?action=soft_delete&id=6' -Method POST
Write-Host "Soft delete product 6: $($delRes.message)"

$restoreRes = Invoke-RestMethod -Uri 'http://localhost:8080/vortex/api/admin/products?action=restore&id=6' -Method POST
Write-Host "Restore product 6: $($restoreRes.message)"
