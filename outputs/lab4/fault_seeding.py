S='src/main/java/com/lekhoi/smart_warehouse/service/'
SEEDS=[
 ('S1',S+'StockDocumentService.java','if (change < 0 && before < quantity) {','if (change < 0 && before <= quantity) {'),
 ('S2',S+'StocktakeService.java','int difference = Math.subtractExact(actual, before);','int difference = Math.subtractExact(before, actual);'),
 ('S3',S+'LowStockAlertService.java','if (quantity <= threshold) {','if (quantity < threshold) {'),
 ('S5',S+'ProductService.java','if (productRepository.existsByProductCode(productCode)) {','if (productRepository.existsByProductCode(request.productCode())) {'),
 ('S6',S+'ProductService.java','status == null ? ProductStatusEnum.ACTIVE : status;','status;'),
 ('S7',S+'SupplierService.java','if (supplier.getStatus() != SupplierStatusEnum.TERMINATED) {','if (supplier.getStatus() != SupplierStatusEnum.INACTIVE) {'),
 ('S8',S+'StockDocumentService.java','&& document.getStatus() != StockDocumentStatusEnum.PENDING_CHECK) {','&& document.getStatus() != StockDocumentStatusEnum.PENDING_CHECK\n                && document.getStatus() != StockDocumentStatusEnum.COMPLETED) {'),
 ('S9',S+'AccountService.java','String username = request.username().trim().toLowerCase(Locale.ROOT);','String username = request.username().trim();'),
 ('S10',S+'AuthService.java','!stored.getExpiryDate().isAfter(Instant.now())','stored.getExpiryDate().isBefore(Instant.now().minusSeconds(300))'),
 ('S11',S+'ReportService.java','csv.append("TOTAL,").append(report.totalImported())','csv.append("TOTAL,").append(report.totalExported())'),
]
import sys
def apply(root, reverse=False):
    for sid,f,old,new in SEEDS:
        p=root+'/'+f; s=open(p,encoding='utf-8',newline='').read()
        a,b=(new,old) if reverse else (old,new)
        # tolerate CRLF files
        if a not in s and a.replace('\n','\r\n') in s: a=a.replace('\n','\r\n'); b=b.replace('\n','\r\n')
        assert s.count(a)==1,(sid,f,s.count(a))
        open(p,'w',encoding='utf-8',newline='').write(s.replace(a,b)); print('applied' if not reverse else 'reverted',sid)
if __name__=='__main__': apply(sys.argv[1], len(sys.argv)>2 and sys.argv[2]=='revert')
