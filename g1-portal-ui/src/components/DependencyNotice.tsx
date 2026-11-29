import React from 'react';
import { Info } from 'lucide-react';

interface Props { lot?: string; role?: string; description: string; }

export const DependencyNotice: React.FC<Props> = ({ description }) => (
  <div className="dep-notice">
    <Info size={15} />
    <div>
      <div className="dep-lot">Mode démonstration</div>
      <div className="dep-desc">{description}</div>
    </div>
  </div>
);
