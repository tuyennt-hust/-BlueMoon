import {
    Modal,
    ModalOverlay,
    ModalContent,
    ModalHeader,
    ModalBody,
    ModalFooter,
    ModalCloseButton,
    Button,
    FormControl,
    FormLabel,
    Input,
    Flex,
    Box,
    Text,
    Select,
    useColorModeValue,
  } from '@chakra-ui/react';
  import { useState, useEffect } from 'react';
  import { WarningIcon } from '@chakra-ui/icons';
  import { feeCampaignApi } from './billingApi';

  const BillModal = ({ isOpen, onClose, mode, userData, onSubmit, error }) => {
    const tomorrow = new Date();
    tomorrow.setDate(tomorrow.getDate() + 1);
    const minDueDate = [tomorrow.getFullYear(), String(tomorrow.getMonth() + 1).padStart(2, '0'), String(tomorrow.getDate()).padStart(2, '0')].join('-');
    const brandStars = useColorModeValue('brand.500', 'brand.400');
    const textColor = useColorModeValue('secondaryGray.900', 'white');
    const [formData, setFormData] = useState({
      ...(mode !== 'non' ? { apartmentNumber: '' } : {}), 
      ...(mode !== 'non' ? { billType: 'FIXED_COST' } : {}), 
      ...(mode !== 'non' ? { description: '' } : {}), 
      ...(mode !== 'non' ? { amount: '' } : {}), 
      ...(mode !== 'non' ? { dueDate: '' } : {}), 
    });
    useEffect(() => {
      if (mode === 'edit' || mode === 'view') {
        setFormData(userData);
      } else {
        setFormData({
            ...(mode !== 'non' ? { apartmentNumber: '' } : {}),
            ...(mode !== 'non' ? { billType: 'FIXED_COST' } : {}),
            ...(mode !== 'non' ? { description: '' } : {}),
            ...(mode !== 'non' ? { amount: '' } : {}),
            ...(mode !== 'non' ? { dueDate: '' } : {}),
            ...(mode !== 'non' ? { billingPeriod: '' } : {}),
            ...(mode !== 'non' ? { campaignId: '' } : {}),
            ...(mode !== 'non' ? { householdId: '' } : {}),
            ...(mode !== 'non' ? { participationConfirmed: false } : {}),
        });
      }
    }, [mode, userData, isOpen]);

    const isContributionCreate = Boolean(isOpen && mode === 'create' && formData?.billType === 'CONTRIBUTION');
    const [contributionCampaigns, setContributionCampaigns] = useState({ loading: false, error: '', items: [] });

    useEffect(() => {
      if (!isContributionCreate) return undefined;
      // Gợi ý đợt đóng góp tự nguyện đang mở; vẫn cho nhập mã trực tiếp khi API lỗi hoặc chưa có dữ liệu.
      let cancelled = false;
      setContributionCampaigns({ loading: true, error: '', items: [] });
      feeCampaignApi
        .list({ status: 'OPEN' })
        .then((data) => {
          if (cancelled) return;
          const items = Array.isArray(data)
            ? data.filter((c) => c && c.mandatory === false && c.status === 'OPEN')
            : [];
          setContributionCampaigns({ loading: false, error: '', items });
        })
        .catch(() => {
          if (cancelled) return;
          setContributionCampaigns({
            loading: false,
            error: 'Không tải được danh sách đợt đóng góp; vẫn có thể nhập mã trực tiếp.',
            items: [],
          });
        });
      return () => {
        cancelled = true;
      };
    }, [isContributionCreate]);

    const handlePickCampaign = (e) => {
      const code = e.target.value;
      if (!code) return;
      const campaign = contributionCampaigns.items.find((c) => c.campaignCode === code);
      setFormData((prev) => ({
        ...prev,
        campaignId: code,
        // Chỉ gợi ý số tiền/nội dung khi người dùng chưa nhập.
        amount: prev.amount === '' || prev.amount == null ? (campaign?.defaultAmount ?? '') : prev.amount,
        description: prev.description ? prev.description : (campaign?.name ?? ''),
      }));
    };

    const handleChange = (e) => {
      const { name, value } = e.target;
      setFormData((prev) => ({ ...prev, [name]: value }));
    };

    const isPaymentLocked =
      mode === 'edit' &&
      (formData?.status === 'PAID' ||
        formData?.status === 'CANCELLED' ||
        Boolean(formData?.transactionId));

    return (
      <Modal isOpen={isOpen} onClose={onClose} size="5xl">
        <ModalOverlay />
        <ModalContent as="form" onSubmit={(event) => {
          event.preventDefault();
          if (mode !== 'view' && !isPaymentLocked) onSubmit(formData);
        }}>
          <ModalHeader>
            {mode === 'create'
              ? 'Tạo hóa đơn'
              : mode === 'edit'
                ? 'Sửa hóa đơn'
                : 'Bill Details'}
          </ModalHeader>
          <ModalCloseButton />
          <ModalBody>
            {isPaymentLocked && (
              <Text role="alert" color="red.500" fontSize="sm" fontWeight="bold" mb="3">
                Hóa đơn đã thanh toán, đã hủy hoặc đã phát sinh giao dịch nên không thể chỉnh sửa.
              </Text>
            )}
            {mode === 'create' && formData.billType === 'CONTRIBUTION' && (
              <Box mb="3">
                <FormControl mb="2">
                  <FormLabel>Chọn nhanh đợt đóng góp tự nguyện đang mở</FormLabel>
                  <Select
                    placeholder={contributionCampaigns.loading ? 'Đang tải đợt đóng góp…' : '— Chọn đợt (hoặc nhập mã bên dưới) —'}
                    value={contributionCampaigns.items.some((c) => c.campaignCode === formData.campaignId) ? formData.campaignId : ''}
                    onChange={handlePickCampaign}
                    isDisabled={contributionCampaigns.loading || contributionCampaigns.items.length === 0}
                  >
                    {contributionCampaigns.items.map((c) => (
                      <option key={c.id ?? c.campaignCode} value={c.campaignCode}>
                        {c.campaignCode} — {c.name} ({c.billingPeriod})
                      </option>
                    ))}
                  </Select>
                  {contributionCampaigns.error && (
                    <Text fontSize="xs" color="orange.500" mt="1">{contributionCampaigns.error}</Text>
                  )}
                  {!contributionCampaigns.loading && !contributionCampaigns.error && contributionCampaigns.items.length === 0 && (
                    <Text fontSize="xs" color="gray.500" mt="1">Chưa có đợt đóng góp tự nguyện nào đang mở; có thể nhập mã trực tiếp.</Text>
                  )}
                </FormControl>
                <FormLabel>Mã đợt đóng góp<Input name="campaignId" value={formData.campaignId || ''} required pattern="[A-Za-z0-9_-]{1,64}" onChange={handleChange}/></FormLabel>
                <FormLabel>ID hộ tham gia<Input name="householdId" type="number" min="1" value={formData.householdId || ''} required onChange={handleChange}/></FormLabel>
                <label><input type="checkbox" required checked={!!formData.participationConfirmed}
                  onChange={e => setFormData({...formData, participationConfirmed: e.target.checked})}/> Hộ đã đăng ký tham gia đợt này</label>
              </Box>
            )}
            {mode === 'create' && ['FIXED_COST', 'SERVICE_COST'].includes(formData.billType) && (
              <FormControl mb="3" isRequired>
                <FormLabel>Kỳ thu</FormLabel>
                <Input type="month" name="billingPeriod" value={formData.billingPeriod || ''} onChange={handleChange}/>
              </FormControl>
            )}
            <Flex direction="row" w="100%" gap="20px">
              <Box flex="1">
                <FormControl>
                  {mode !== 'non' && (
                    <>
                      <FormLabel
                        display="flex"
                        ms="4px"
                        fontSize="sm"
                        fontWeight="500"
                        color={textColor}
                        mb="8px"
                      >
                        Apartment Number<Text color={brandStars}>*</Text>
                      </FormLabel>
                      <Input
                        type="text"
                        name="apartmentNumber"
                        isRequired={true}
                        variant="auth"
                        fontSize="sm"
                        ms={{ base: '0px', md: '0px' }}
                        mb="24px"
                        fontWeight="500"
                        size="lg"
                        value={formData.apartmentNumber}
                        onChange={handleChange}
                        isReadOnly={mode === 'view' || mode === 'edit'}
                      />
                    </>
                  )}
  
                  {mode !== 'view' && (
                    <>
                    <FormLabel
                      display="flex"
                      ms="4px"
                      fontSize="sm"
                      fontWeight="500"
                      color={textColor}
                      mb="8px"
                    >
                      Bill Type<Text color={brandStars}>*</Text>
                    </FormLabel>
                    <Select
                      name="billType"
                      isRequired={true}
                      variant="auth"
                      fontSize="sm"
                      ms={{ base: '0px', md: '0px' }}
                      mb="24px"
                      fontWeight="500"
                      size="lg"
                      value={formData.billType}
                      onChange={handleChange}
                      isReadOnly={mode === 'view'}
                      isDisabled={isPaymentLocked || (mode === 'edit' && Boolean(formData.feeCode || formData.campaignId))}
                    >
                      <option value="FIXED_COST">FIXED_COST</option>
                      <option value="SERVICE_COST">SERVICE_COST</option>
                      <option value="CONTRIBUTION">Đóng góp tự nguyện</option>
                    </Select>
                    </>
                  )}

{mode === 'view' && (
                    <>
                    <FormLabel
                        display="flex"
                        ms="4px"
                        fontSize="sm"
                        fontWeight="500"
                        color={textColor}
                        mb="8px"
                      >
                        Bill Type<Text color={brandStars}>*</Text>
                      </FormLabel>
                      <Input
                        name="billType"
                        isRequired={true}
                        variant="auth"
                        fontSize="sm"
                        ms={{ base: '0px', md: '0px' }}
                        mb="24px"
                        fontWeight="500"
                        size="lg"
                        value={formData.billType}
                        onChange={handleChange}
                        isReadOnly={mode === 'view'}
                      />
                    </>
                  )}

                     {mode !== 'non' && (
                    <>
                      <FormLabel
                        display="flex"
                        ms="4px"
                        fontSize="sm"
                        fontWeight="500"
                        color={textColor}
                        mb="8px"
                      >
                        Due Date (YYYY-MM-DD)<Text color={brandStars}>*</Text>
                      </FormLabel>
                      <Input
                        name="dueDate"
                        type="date"
                        min={minDueDate}
                        aria-label="Due date (must be after today)"
                        isRequired={true}
                        variant="auth"
                        fontSize="sm"
                        ms={{ base: '0px', md: '0px' }}
                        mb="24px"
                        fontWeight="500"
                        size="lg"
                        value={formData.dueDate}
                        onChange={handleChange}
                        isReadOnly={mode === 'view' || isPaymentLocked}
                      />
                    </>
                  )}
  
                </FormControl>
              </Box>
  
              <Box flex="1">
                <FormControl>
                  <FormLabel
                    display="flex"
                    ms="4px"
                    fontSize="sm"
                    fontWeight="500"
                    color={textColor}
                    mb="8px"
                  >
                    Description<Text color={brandStars}>*</Text>
                  </FormLabel>
                  <Input
                    name="description"
                    isRequired={true}
                    variant="auth"
                    fontSize="sm"
                    ms={{ base: '0px', md: '0px' }}
                    mb="24px"
                    fontWeight="500"
                    size="lg"
                    value={formData.description}
                    onChange={handleChange}
                    isReadOnly={mode === 'view' || isPaymentLocked}
                  />
  
                  <FormLabel
                    display="flex"
                    ms="4px"
                    fontSize="sm"
                    fontWeight="500"
                    color={textColor}
                    mb="8px"
                  >
                    Amount (VND)<Text color={brandStars}>*</Text>
                  </FormLabel>
                  <Input
                    name="amount"
                    type="number"
                    min="1"
                    step="1"
                    isRequired={true}
                    variant="auth"
                    fontSize="sm"
                    ms={{ base: '0px', md: '0px' }}
                    mb="24px"
                    fontWeight="500"
                    size="lg"
                    value={formData.amount}
                    onChange={handleChange}
                    isReadOnly={mode === 'view' || isPaymentLocked}
                  />

                  {mode === 'view' && (
                    <Box mt="2" mb="3" p="3" borderWidth="1px" borderRadius="md" data-testid="bill-snapshot-info">
                      <Text fontSize="sm" fontWeight="600" mb="2">Thông tin snapshot lúc phát hành</Text>
                      <Text fontSize="sm">Kỳ thu: {formData?.billingPeriod || '—'}</Text>
                      <Text fontSize="sm">Mã phí: {formData?.feeCode || '—'}</Text>
                      <Text fontSize="sm">Mã đợt đóng góp: {formData?.campaignId || '—'}</Text>
                      <Text fontSize="sm">ID hộ chịu phí: {formData?.householdId ?? '—'}</Text>
                      <Text fontSize="sm">ID đại diện lúc phát hành: {formData?.representativeResidentIdAtIssue ?? '—'}</Text>
                      <Text fontSize="sm">Trạng thái: {formData?.status || '—'}</Text>
                      <Text fontSize="sm">Phương thức thanh toán: {formData?.paymentMethod || '—'}</Text>
                      <Text fontSize="sm">Mã tham chiếu thanh toán: {formData?.paymentReferenceCode || '—'}</Text>
                      <Text fontSize="sm">Mã giao dịch: {formData?.transactionId || '—'}</Text>
                    </Box>
                  )}

                  {error && (
                    <Box ms="4px" mb="8px">
                      {error.map((errMsg, index) => (
                        <Text
                          key={index}
                          fontSize="sm"
                          fontWeight="bold"
                          color="red.500"
                          display="flex"
                          alignItems="center"
                        >
                          <WarningIcon boxSize={4} color="red.500" mr={2} />{' '}
                          {/* Icon cảnh báo */}
                          {errMsg}
                        </Text>
                      ))}
                    </Box>
                  )}
                </FormControl>
              </Box>
            </Flex>
          </ModalBody>
  
          <ModalFooter>
            {mode !== 'view' && !isPaymentLocked && (
              <Button
                variant="darkBrand"
                color="white"
                fontSize="sm"
                fontWeight="500"
                borderRadius="10px"
                px="15px"
                py="5px"
                type="submit"
              >
                Save
              </Button>
            )}
            <Button
              type="button"
              variant="whiteBrand"
              color="dark"
              fontSize="sm"
              fontWeight="500"
              borderRadius="10px"
              px="15px"
              py="5px"
              onClick={onClose}
            >
              Close
            </Button>
          </ModalFooter>
        </ModalContent>
      </Modal>
    );
  };
  
  export default BillModal;
