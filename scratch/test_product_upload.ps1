$boundary = [System.Guid]::NewGuid().ToString()
$LF = "`r`n"

$ms = New-Object System.IO.MemoryStream

function Write-FormText($name, $val) {
    $header = "--$boundary$LF" + "Content-Disposition: form-data; name=`"$name`"$LF$LF" + "$val$LF"
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($header)
    $ms.Write($bytes, 0, $bytes.Length)
}

Write-FormText "title" "Aero-Shell Prototype Jacket"
Write-FormText "sku" "VTX-007"
Write-FormText "category" "outerwear"
Write-FormText "gender" "unisex"
Write-FormText "price" "42000.00"
Write-FormText "description" "Next-gen hydrophobic membrane jacket with magnetic fidlock."

$imageBytes = [System.IO.File]::ReadAllBytes("src/main/webapp/assets/hoodie.jpg")
$fileHeader = "--$boundary$LF" + "Content-Disposition: form-data; name=`"images`"; filename=`"prototype_sample.jpg`"$LF" + "Content-Type: image/jpeg$LF$LF"
$fhBytes = [System.Text.Encoding]::UTF8.GetBytes($fileHeader)
$ms.Write($fhBytes, 0, $fhBytes.Length)
$ms.Write($imageBytes, 0, $imageBytes.Length)

$footer = "$LF--$boundary--$LF"
$ftBytes = [System.Text.Encoding]::UTF8.GetBytes($footer)
$ms.Write($ftBytes, 0, $ftBytes.Length)

$body = $ms.ToArray()

$response = Invoke-RestMethod -Uri "http://localhost:8080/vortex/api/admin/products" -Method POST -ContentType "multipart/form-data; boundary=$boundary" -Body $body
Write-Host "Create product response: $($response.message) | Success: $($response.status)"

$products = Invoke-RestMethod -Uri "http://localhost:8080/vortex/api/admin/products" -Method GET
Write-Host "Total products now: $($products.data.Count)"
$latest = $products.data[0]
Write-Host "Latest created: $($latest.title) | Price: $($latest.price) | Images: $($latest.images -join ', ')"
